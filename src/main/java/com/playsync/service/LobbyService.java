package com.playsync.service;

import com.playsync.dto.CreateLobbyRequest;
import com.playsync.dto.JoinLobbyRequest;
import com.playsync.dto.LobbyResponse;
import com.playsync.dto.UpdateLobbyRequest;
import com.playsync.entity.AllocationMode;
import com.playsync.entity.Booking;
import com.playsync.entity.BookingStatus;
import com.playsync.entity.Lobby;
import com.playsync.entity.LobbyParticipant;
import com.playsync.entity.LobbyStatus;
import com.playsync.entity.Resource;
import com.playsync.entity.SkillLevel;
import com.playsync.entity.Sport;
import com.playsync.entity.User;
import com.playsync.entity.WaitlistStatus;
import com.playsync.entity.WaitlistTargetType;
import com.playsync.exception.BadRequestException;
import com.playsync.exception.ConflictException;
import com.playsync.exception.ForbiddenOperationException;
import com.playsync.exception.ResourceNotFoundException;
import com.playsync.repository.LobbyParticipantRepository;
import com.playsync.repository.LobbyRepository;
import com.playsync.repository.PooledSessionRepository;
import com.playsync.repository.ResourceRepository;
import com.playsync.repository.UserRepository;
import com.playsync.repository.WaitlistEntryRepository;
import com.playsync.security.AuthenticatedUserService;
import com.playsync.service.IdempotencyService.IdempotentResult;
import com.playsync.strategy.AllocationCommand;
import com.playsync.strategy.BookingAllocationStrategy;
import com.playsync.strategy.BookingAllocationStrategyResolver;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LobbyService {

    private static final int DEFAULT_HOLD_MINUTES = 30;
    private static final String INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final LobbyRepository lobbyRepository;
    private final LobbyParticipantRepository lobbyParticipantRepository;
    private final ResourceRepository resourceRepository;
    private final UserRepository userRepository;
    private final PooledSessionRepository pooledSessionRepository;
    private final WaitlistEntryRepository waitlistEntryRepository;
    private final BookingAllocationStrategyResolver strategyResolver;
    private final AuthenticatedUserService authenticatedUserService;
    private final IdempotencyService idempotencyService;
    private final WaitlistService waitlistService;

    public LobbyService(
            LobbyRepository lobbyRepository,
            LobbyParticipantRepository lobbyParticipantRepository,
            ResourceRepository resourceRepository,
            UserRepository userRepository,
            PooledSessionRepository pooledSessionRepository,
            WaitlistEntryRepository waitlistEntryRepository,
            BookingAllocationStrategyResolver strategyResolver,
            AuthenticatedUserService authenticatedUserService,
            IdempotencyService idempotencyService,
            WaitlistService waitlistService) {
        this.lobbyRepository = lobbyRepository;
        this.lobbyParticipantRepository = lobbyParticipantRepository;
        this.resourceRepository = resourceRepository;
        this.userRepository = userRepository;
        this.pooledSessionRepository = pooledSessionRepository;
        this.waitlistEntryRepository = waitlistEntryRepository;
        this.strategyResolver = strategyResolver;
        this.authenticatedUserService = authenticatedUserService;
        this.idempotencyService = idempotencyService;
        this.waitlistService = waitlistService;
    }

    @Transactional
    public LobbyResponse createLobby(CreateLobbyRequest request) {
        Long hostUserId = authenticatedUserService.requireCurrentUserId();
        User host = userRepository.findById(hostUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found: " + hostUserId));
        Resource resource = resourceRepository.findActiveByIdWithVenue(request.resourceId())
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found: " + request.resourceId()));

        if (request.minQuorum() > request.maxPlayers()) {
            throw new BadRequestException("minQuorum cannot exceed maxPlayers.");
        }
        if (resource.getSport() != request.sport()) {
            throw new BadRequestException("Lobby sport must match the selected resource sport (" + resource.getSport() + ").");
        }

        int holdMinutes = DEFAULT_HOLD_MINUTES;
        if (request.holdMinutes() != null) {
            holdMinutes = request.holdMinutes();
        }
        Instant now = Instant.now();
        Instant holdExpiresAt = now.plus(holdMinutes, ChronoUnit.MINUTES);

        int spotsToReserve = 1;
        if (resource.getAllocationMode() == AllocationMode.POOLED) {
            spotsToReserve = request.maxPlayers();
        }

        BookingAllocationStrategy strategy = strategyResolver.resolve(resource.getAllocationMode());
        Booking booking = strategy.allocate(new AllocationCommand(
                host,
                resource,
                request.startTime(),
                request.endTime(),
                request.pooledSessionId(),
                spotsToReserve,
                BookingStatus.LOBBY_OPEN,
                holdExpiresAt));

        if (!holdExpiresAt.isBefore(booking.getStartTime())) {
            holdExpiresAt = booking.getStartTime();
            booking.setHoldExpiresAt(holdExpiresAt);
        }

        String inviteCode = resolveInviteCode(request.isPublic(), request.inviteCode());
        Lobby lobby = new Lobby(
                booking,
                host,
                resource,
                resource.getVenue(),
                request.title().trim(),
                request.sport(),
                request.skillLevel(),
                request.maxPlayers(),
                request.minQuorum(),
                1,
                request.isPublic(),
                inviteCode,
                LobbyStatus.OPEN,
                booking.getStartTime(),
                booking.getEndTime(),
                holdExpiresAt);

        Lobby savedLobby = lobbyRepository.saveAndFlush(lobby);
        lobbyParticipantRepository.saveAndFlush(new LobbyParticipant(savedLobby, host));
        return toLobbyResponse(savedLobby, List.of(host.getId()), true);
    }

    @Transactional(readOnly = true)
    public List<LobbyResponse> discoverPublicLobbies(
            Sport sport,
            SkillLevel skillLevel,
            Instant from,
            Instant to,
            Double lat,
            Double lng,
            Double radiusKm) {
        String sportName = null;
        if (sport != null) {
            sportName = sport.name();
        }
        String skillName = null;
        if (skillLevel != null) {
            skillName = skillLevel.name();
        }

        Instant now = Instant.now();
        List<Lobby> lobbies;
        if (lat != null || lng != null || radiusKm != null) {
            if (lat == null || lng == null || radiusKm == null) {
                throw new BadRequestException("lat, lng, and radiusKm must all be provided together.");
            }
            if (radiusKm <= 0) {
                throw new BadRequestException("radiusKm must be strictly positive.");
            }
            lobbies = lobbyRepository.discoverPublicLobbiesNearby(
                    now, sportName, skillName, from, to, lat, lng, radiusKm);
        } else {
            lobbies = lobbyRepository.discoverPublicLobbies(now, sportName, skillName, from, to);
        }

        List<LobbyResponse> responses = new ArrayList<>();
        for (Lobby lobby : lobbies) {
            List<Long> participantIds = loadParticipantIds(lobby.getId());
            responses.add(toLobbyResponse(lobby, participantIds, false));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public LobbyResponse getLobby(Long lobbyId, String inviteCode) {
        Lobby lobby = lobbyRepository.findByIdWithDetails(lobbyId)
                .orElseThrow(() -> new ResourceNotFoundException("Lobby not found: " + lobbyId));

        Optional<Long> currentUserId = authenticatedUserService.getOptionalCurrentUserId();
        boolean isParticipant = false;
        if (currentUserId.isPresent()) {
            isParticipant = lobbyParticipantRepository.existsByLobbyIdAndUserId(lobbyId, currentUserId.get());
        }

        if (!lobby.isPublicLobby()) {
            boolean inviteValid = inviteCode != null && inviteCode.equals(lobby.getInviteCode());
            if (!isParticipant && !inviteValid) {
                throw new ForbiddenOperationException("Private lobby requires participant access or a valid invite code.");
            }
        }

        boolean includeInviteCode = isParticipant
                && currentUserId.isPresent()
                && lobby.getHostUser().getId().equals(currentUserId.get());
        return toLobbyResponse(lobby, loadParticipantIds(lobbyId), includeInviteCode);
    }

    @Transactional
    public LobbyResponse updateLobby(Long lobbyId, UpdateLobbyRequest request) {
        Long userId = authenticatedUserService.requireCurrentUserId();
        Lobby lobby = lobbyRepository.findByIdForUpdate(lobbyId)
                .orElseThrow(() -> new ResourceNotFoundException("Lobby not found: " + lobbyId));

        if (!lobby.getHostUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("Only the lobby host can edit this lobby.");
        }
        if (lobby.getStatus() != LobbyStatus.OPEN && lobby.getStatus() != LobbyStatus.CONFIRMED) {
            throw new ConflictException("Closed lobbies cannot be edited.");
        }

        lobby.setTitle(request.title().trim());
        lobby.setSkillLevel(request.skillLevel());
        lobby.setPublicLobby(request.isPublic());

        if (request.isPublic()) {
            lobby.setInviteCode(null);
        } else {
            if (request.inviteCode() != null && !request.inviteCode().isBlank()) {
                String normalized = request.inviteCode().trim();
                if (!normalized.equals(lobby.getInviteCode()) && lobbyRepository.existsByInviteCode(normalized)) {
                    throw new ConflictException("Invite code is already in use.");
                }
                lobby.setInviteCode(normalized);
            } else if (lobby.getInviteCode() == null) {
                lobby.setInviteCode(generateUniqueInviteCode());
            }
        }

        Lobby saved = lobbyRepository.saveAndFlush(lobby);
        return toLobbyResponse(saved, loadParticipantIds(lobbyId), true);
    }

    @Transactional
    public IdempotentResult<LobbyResponse> joinLobby(
            Long lobbyId,
            JoinLobbyRequest request,
            String idempotencyKey) {
        Long userId = authenticatedUserService.requireCurrentUserId();
        JoinLobbyRequest safeRequest = request;
        if (safeRequest == null) {
            safeRequest = new JoinLobbyRequest(null);
        }
        JoinLobbyRequest finalRequest = safeRequest;
        String endpoint = "POST:/api/v1/lobbies/" + lobbyId + "/join";
        return idempotencyService.execute(
                userId,
                endpoint,
                idempotencyKey,
                finalRequest,
                200,
                LobbyResponse.class,
                () -> executeJoinLobby(lobbyId, userId, finalRequest));
    }

    @Transactional
    public LobbyResponse leaveLobby(Long lobbyId) {
        Long userId = authenticatedUserService.requireCurrentUserId();
        Lobby lobby = lobbyRepository.findByIdForUpdate(lobbyId)
                .orElseThrow(() -> new ResourceNotFoundException("Lobby not found: " + lobbyId));

        if (lobby.getHostUser().getId().equals(userId)) {
            throw new ConflictException("Lobby host cannot leave; cancel the lobby instead.");
        }
        if (lobby.getStatus() != LobbyStatus.OPEN && lobby.getStatus() != LobbyStatus.CONFIRMED) {
            throw new ConflictException("Cannot leave a lobby with status: " + lobby.getStatus());
        }

        LobbyParticipant participant = lobbyParticipantRepository.findByLobbyIdAndUserId(lobbyId, userId)
                .orElseThrow(() -> new ConflictException("You are not a participant in this lobby."));

        lobbyParticipantRepository.delete(participant);
        lobbyParticipantRepository.flush();

        boolean offeredToWaitlist = waitlistService.handleFreedLobbySpot(lobbyId);
        if (!offeredToWaitlist && lobby.getCurrentPlayers() > 0) {
            lobby.setCurrentPlayers(lobby.getCurrentPlayers() - 1);
        }
        Lobby saved = lobbyRepository.saveAndFlush(lobby);
        return toLobbyResponse(saved, loadParticipantIds(lobbyId), false);
    }

    @Transactional
    public LobbyResponse cancelLobby(Long lobbyId) {
        Long userId = authenticatedUserService.requireCurrentUserId();
        Lobby lobby = lobbyRepository.findByIdForUpdate(lobbyId)
                .orElseThrow(() -> new ResourceNotFoundException("Lobby not found: " + lobbyId));

        if (!lobby.getHostUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("Only the lobby host can cancel this lobby.");
        }
        if (lobby.getStatus() != LobbyStatus.OPEN && lobby.getStatus() != LobbyStatus.CONFIRMED) {
            throw new ConflictException("Lobby cannot be cancelled in status: " + lobby.getStatus());
        }

        lobby.setStatus(LobbyStatus.CANCELLED);
        Booking booking = lobby.getBooking();
        booking.setStatus(BookingStatus.CANCELLED);
        booking.setHoldExpiresAt(null);

        if (booking.getAllocationMode() == AllocationMode.POOLED && booking.getPooledSession() != null) {
            pooledSessionRepository.releaseSpotsAtomically(booking.getPooledSession().getId(), booking.getSpots());
        }

        waitlistEntryRepository.resolveActiveEntriesForTarget(
                WaitlistTargetType.LOBBY,
                lobbyId,
                WaitlistStatus.CANCELLED,
                Instant.now());

        Lobby saved = lobbyRepository.saveAndFlush(lobby);
        return toLobbyResponse(saved, loadParticipantIds(lobbyId), true);
    }

    private LobbyResponse executeJoinLobby(Long lobbyId, Long userId, JoinLobbyRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found: " + userId));
        Lobby lobby = lobbyRepository.findByIdForUpdate(lobbyId)
                .orElseThrow(() -> new ResourceNotFoundException("Lobby not found: " + lobbyId));

        if (lobby.getStatus() != LobbyStatus.OPEN && lobby.getStatus() != LobbyStatus.CONFIRMED) {
            throw new ConflictException("Lobby is not open for joining. Current status: " + lobby.getStatus());
        }
        if (!lobby.getStartTime().isAfter(Instant.now())) {
            throw new ConflictException("Lobby match has already started.");
        }
        if (!lobby.isPublicLobby()) {
            if (request.inviteCode() == null || !request.inviteCode().equals(lobby.getInviteCode())) {
                throw new ForbiddenOperationException("Valid invite code is required to join this private lobby.");
            }
        }
        if (lobbyParticipantRepository.existsByLobbyIdAndUserId(lobbyId, userId)) {
            throw new ConflictException("Player has already joined this lobby.");
        }
        if (lobby.getCurrentPlayers() >= lobby.getMaxPlayers()) {
            throw new ConflictException("Lobby is full; join the waitlist instead.");
        }

        lobbyParticipantRepository.saveAndFlush(new LobbyParticipant(lobby, user));
        int updatedPlayers = lobby.getCurrentPlayers() + 1;
        lobby.setCurrentPlayers(updatedPlayers);

        if (updatedPlayers >= lobby.getMinQuorum() && lobby.getBooking().getStatus() == BookingStatus.LOBBY_OPEN) {
            lobby.getBooking().setStatus(BookingStatus.CONFIRMED);
            lobby.getBooking().setHoldExpiresAt(null);
            lobby.setStatus(LobbyStatus.CONFIRMED);
        }

        Lobby saved = lobbyRepository.saveAndFlush(lobby);
        return toLobbyResponse(saved, loadParticipantIds(lobbyId), false);
    }

    private String resolveInviteCode(boolean isPublic, String requestedCode) {
        if (isPublic) {
            return null;
        }
        if (requestedCode != null && !requestedCode.isBlank()) {
            String trimmed = requestedCode.trim();
            if (lobbyRepository.existsByInviteCode(trimmed)) {
                throw new ConflictException("Invite code is already in use.");
            }
            return trimmed;
        }
        return generateUniqueInviteCode();
    }

    private String generateUniqueInviteCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder builder = new StringBuilder(8);
            for (int i = 0; i < 8; i++) {
                int idx = SECURE_RANDOM.nextInt(INVITE_ALPHABET.length());
                builder.append(INVITE_ALPHABET.charAt(idx));
            }
            String candidate = builder.toString();
            if (!lobbyRepository.existsByInviteCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate a unique lobby invite code.");
    }

    private List<Long> loadParticipantIds(Long lobbyId) {
        List<LobbyParticipant> participants = lobbyParticipantRepository.findByLobbyIdOrderByJoinedAtAsc(lobbyId);
        List<Long> ids = new ArrayList<>();
        for (LobbyParticipant participant : participants) {
            ids.add(participant.getUser().getId());
        }
        return ids;
    }

    private LobbyResponse toLobbyResponse(Lobby lobby, List<Long> participantIds, boolean includeInviteCode) {
        String visibleInviteCode = null;
        if (includeInviteCode) {
            visibleInviteCode = lobby.getInviteCode();
        }
        return new LobbyResponse(
                lobby.getId(),
                lobby.getBooking().getId(),
                lobby.getBooking().getStatus(),
                lobby.getHostUser().getId(),
                lobby.getResource().getId(),
                lobby.getResource().getName(),
                lobby.getVenue().getId(),
                lobby.getVenue().getName(),
                lobby.getTitle(),
                lobby.getSport(),
                lobby.getSkillLevel(),
                lobby.getMaxPlayers(),
                lobby.getMinQuorum(),
                lobby.getCurrentPlayers(),
                lobby.isPublicLobby(),
                visibleInviteCode,
                lobby.getStatus(),
                lobby.getStartTime(),
                lobby.getEndTime(),
                lobby.getHoldExpiresAt(),
                participantIds,
                lobby.getCreatedAt());
    }
}
