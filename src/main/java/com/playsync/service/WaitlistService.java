package com.playsync.service;

import com.playsync.config.PlaySyncProperties;
import com.playsync.dto.JoinWaitlistRequest;
import com.playsync.dto.WaitlistEntryResponse;
import com.playsync.entity.AllocationMode;
import com.playsync.entity.Booking;
import com.playsync.entity.BookingStatus;
import com.playsync.entity.Lobby;
import com.playsync.entity.LobbyParticipant;
import com.playsync.entity.LobbyStatus;
import com.playsync.entity.PooledSession;
import com.playsync.entity.PooledSessionStatus;
import com.playsync.entity.User;
import com.playsync.entity.WaitlistEntry;
import com.playsync.entity.WaitlistStatus;
import com.playsync.entity.WaitlistTargetType;
import com.playsync.exception.ConflictException;
import com.playsync.exception.ForbiddenOperationException;
import com.playsync.exception.ResourceNotFoundException;
import com.playsync.repository.BookingRepository;
import com.playsync.repository.LobbyParticipantRepository;
import com.playsync.repository.LobbyRepository;
import com.playsync.repository.PooledSessionRepository;
import com.playsync.repository.UserRepository;
import com.playsync.repository.WaitlistEntryRepository;
import com.playsync.security.AuthenticatedUserService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WaitlistService {

    private final WaitlistEntryRepository waitlistEntryRepository;
    private final UserRepository userRepository;
    private final PooledSessionRepository pooledSessionRepository;
    private final BookingRepository bookingRepository;
    private final LobbyRepository lobbyRepository;
    private final LobbyParticipantRepository lobbyParticipantRepository;
    private final AuthenticatedUserService authenticatedUserService;
    private final PlaySyncProperties properties;

    public WaitlistService(
            WaitlistEntryRepository waitlistEntryRepository,
            UserRepository userRepository,
            PooledSessionRepository pooledSessionRepository,
            BookingRepository bookingRepository,
            LobbyRepository lobbyRepository,
            LobbyParticipantRepository lobbyParticipantRepository,
            AuthenticatedUserService authenticatedUserService,
            PlaySyncProperties properties) {
        this.waitlistEntryRepository = waitlistEntryRepository;
        this.userRepository = userRepository;
        this.pooledSessionRepository = pooledSessionRepository;
        this.bookingRepository = bookingRepository;
        this.lobbyRepository = lobbyRepository;
        this.lobbyParticipantRepository = lobbyParticipantRepository;
        this.authenticatedUserService = authenticatedUserService;
        this.properties = properties;
    }

    @Transactional
    public WaitlistEntryResponse joinWaitlist(JoinWaitlistRequest request) {
        Long userId = authenticatedUserService.requireCurrentUserId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found: " + userId));

        Instant now = Instant.now();
        if (request.targetType() == WaitlistTargetType.POOLED_SESSION) {
            PooledSession session = pooledSessionRepository.findByIdForUpdate(request.targetId())
                    .orElseThrow(() -> new ResourceNotFoundException("Pooled session not found: " + request.targetId()));
            if (session.getStatus() != PooledSessionStatus.OPEN) {
                throw new ConflictException("Pooled session is not open.");
            }
            if (!session.getStartTime().isAfter(now)) {
                throw new ConflictException("Cannot join waitlist for a session that has already started.");
            }
            if (session.getBookedSpots() < session.getMaxCapacity()) {
                throw new ConflictException("Spots are currently available in this session; book directly instead.");
            }
        } else {
            Lobby lobby = lobbyRepository.findByIdForUpdate(request.targetId())
                    .orElseThrow(() -> new ResourceNotFoundException("Lobby not found: " + request.targetId()));
            if (lobby.getStatus() != LobbyStatus.OPEN && lobby.getStatus() != LobbyStatus.CONFIRMED) {
                throw new ConflictException("Lobby is not open for participation.");
            }
            if (!lobby.getStartTime().isAfter(now)) {
                throw new ConflictException("Cannot join waitlist for a lobby that has already started.");
            }
            if (!lobby.isPublicLobby()) {
                if (request.inviteCode() == null || !request.inviteCode().equals(lobby.getInviteCode())) {
                    throw new ForbiddenOperationException("Valid invite code is required for a private lobby.");
                }
            }
            if (lobbyParticipantRepository.existsByLobbyIdAndUserId(lobby.getId(), userId)) {
                throw new ConflictException("You are already a participant in this lobby.");
            }
            if (lobby.getCurrentPlayers() < lobby.getMaxPlayers()) {
                throw new ConflictException("Lobby still has open spots; join directly instead.");
            }
        }

        WaitlistEntry entry = new WaitlistEntry(
                user,
                request.targetType(),
                request.targetId(),
                1,
                WaitlistStatus.WAITLISTED);
        WaitlistEntry saved = waitlistEntryRepository.saveAndFlush(entry);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<WaitlistEntryResponse> getMyWaitlistEntries() {
        Long userId = authenticatedUserService.requireCurrentUserId();
        List<WaitlistEntry> entries = waitlistEntryRepository.findByUserIdOrderByCreatedAtDesc(userId);
        List<WaitlistEntryResponse> responses = new ArrayList<>();
        for (WaitlistEntry entry : entries) {
            responses.add(toResponse(entry));
        }
        return responses;
    }

    @Transactional
    public WaitlistEntryResponse withdraw(Long entryId) {
        Long userId = authenticatedUserService.requireCurrentUserId();
        WaitlistEntry entry = waitlistEntryRepository.findByIdForUpdate(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Waitlist entry not found: " + entryId));

        if (!entry.getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You do not own this waitlist entry.");
        }

        WaitlistStatus previousStatus = entry.getStatus();
        if (previousStatus != WaitlistStatus.WAITLISTED && previousStatus != WaitlistStatus.OFFERED) {
            throw new ConflictException("Waitlist entry cannot be withdrawn in status: " + previousStatus);
        }

        Instant now = Instant.now();
        entry.setStatus(WaitlistStatus.CANCELLED);
        entry.setResolvedAt(now);
        WaitlistEntry saved = waitlistEntryRepository.saveAndFlush(entry);

        if (previousStatus == WaitlistStatus.OFFERED) {
            cascadeFreedSpot(saved.getTargetType(), saved.getTargetId(), saved.getRequestedSpots());
        }
        return toResponse(saved);
    }

    @Transactional
    public WaitlistEntryResponse acceptOffer(Long entryId) {
        Long userId = authenticatedUserService.requireCurrentUserId();
        WaitlistEntry entry = waitlistEntryRepository.findByIdForUpdate(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Waitlist entry not found: " + entryId));

        if (!entry.getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You do not own this waitlist entry.");
        }
        if (entry.getStatus() != WaitlistStatus.OFFERED) {
            throw new ConflictException("Waitlist entry is not currently in OFFERED status.");
        }

        Instant now = Instant.now();
        if (entry.getOfferExpiresAt() == null || !entry.getOfferExpiresAt().isAfter(now)) {
            throw new ConflictException("Waitlist offer has already expired.");
        }

        if (entry.getTargetType() == WaitlistTargetType.POOLED_SESSION) {
            PooledSession session = pooledSessionRepository.findByIdForUpdate(entry.getTargetId())
                    .orElseThrow(() -> new ResourceNotFoundException("Pooled session not found: " + entry.getTargetId()));
            if (session.getStatus() != PooledSessionStatus.OPEN) {
                throw new ConflictException("Pooled session is no longer open.");
            }
            BigDecimal totalPrice = session.getPricePerSpot()
                    .multiply(BigDecimal.valueOf(entry.getRequestedSpots()))
                    .setScale(2, RoundingMode.HALF_UP);

            Booking booking = new Booking(
                    entry.getUser(),
                    session.getResource(),
                    session,
                    AllocationMode.POOLED,
                    BookingStatus.CONFIRMED,
                    session.getStartTime(),
                    session.getEndTime(),
                    session.getEndTime(),
                    entry.getRequestedSpots(),
                    totalPrice,
                    null);
            bookingRepository.saveAndFlush(booking);
        } else {
            Lobby lobby = lobbyRepository.findByIdForUpdate(entry.getTargetId())
                    .orElseThrow(() -> new ResourceNotFoundException("Lobby not found: " + entry.getTargetId()));
            if (lobby.getStatus() != LobbyStatus.OPEN && lobby.getStatus() != LobbyStatus.CONFIRMED) {
                throw new ConflictException("Lobby is no longer open.");
            }
            if (lobbyParticipantRepository.existsByLobbyIdAndUserId(lobby.getId(), userId)) {
                throw new ConflictException("You are already a participant in this lobby.");
            }
            lobbyParticipantRepository.saveAndFlush(new LobbyParticipant(lobby, entry.getUser()));
            if (lobby.getCurrentPlayers() >= lobby.getMinQuorum()
                    && lobby.getBooking().getStatus() == BookingStatus.LOBBY_OPEN) {
                lobby.getBooking().setStatus(BookingStatus.CONFIRMED);
                lobby.getBooking().setHoldExpiresAt(null);
                lobby.setStatus(LobbyStatus.CONFIRMED);
                lobbyRepository.save(lobby);
            }
        }

        entry.setStatus(WaitlistStatus.ACCEPTED);
        entry.setResolvedAt(now);
        WaitlistEntry saved = waitlistEntryRepository.saveAndFlush(entry);
        return toResponse(saved);
    }

    @Transactional
    public WaitlistEntryResponse declineOffer(Long entryId) {
        Long userId = authenticatedUserService.requireCurrentUserId();
        WaitlistEntry entry = waitlistEntryRepository.findByIdForUpdate(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Waitlist entry not found: " + entryId));

        if (!entry.getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You do not own this waitlist entry.");
        }
        if (entry.getStatus() != WaitlistStatus.OFFERED) {
            throw new ConflictException("Waitlist entry is not currently in OFFERED status.");
        }

        entry.setStatus(WaitlistStatus.DECLINED);
        entry.setResolvedAt(Instant.now());
        WaitlistEntry saved = waitlistEntryRepository.saveAndFlush(entry);

        cascadeFreedSpot(saved.getTargetType(), saved.getTargetId(), saved.getRequestedSpots());
        return toResponse(saved);
    }

    @Transactional
    public void handleFreedPooledSpots(Long pooledSessionId, int freedSpots) {
        if (freedSpots <= 0) {
            return;
        }
        PooledSession session = pooledSessionRepository.findById(pooledSessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Pooled session not found: " + pooledSessionId));

        Instant now = Instant.now();
        if (session.getStatus() != PooledSessionStatus.OPEN || !session.getStartTime().isAfter(now)) {
            pooledSessionRepository.releaseSpotsAtomically(pooledSessionId, freedSpots);
            return;
        }

        int promotedCount = 0;
        Instant offerExpiresAt = now.plus(properties.getBooking().getWaitlistOfferMinutes(), ChronoUnit.MINUTES);
        for (int i = 0; i < freedSpots; i++) {
            Optional<WaitlistEntry> nextOpt = waitlistEntryRepository.findOldestWaitlistedForUpdateSkipLocked(
                    WaitlistTargetType.POOLED_SESSION.name(),
                    pooledSessionId);
            if (nextOpt.isEmpty()) {
                break;
            }
            WaitlistEntry next = nextOpt.get();
            next.setStatus(WaitlistStatus.OFFERED);
            next.setOfferExpiresAt(offerExpiresAt);
            waitlistEntryRepository.saveAndFlush(next);
            promotedCount++;
        }

        int unofferedSpots = freedSpots - promotedCount;
        if (unofferedSpots > 0) {
            pooledSessionRepository.releaseSpotsAtomically(pooledSessionId, unofferedSpots);
        }
    }

    @Transactional
    public boolean handleFreedLobbySpot(Long lobbyId) {
        Optional<WaitlistEntry> nextOpt = waitlistEntryRepository.findOldestWaitlistedForUpdateSkipLocked(
                WaitlistTargetType.LOBBY.name(),
                lobbyId);
        if (nextOpt.isEmpty()) {
            return false;
        }
        Instant now = Instant.now();
        Instant offerExpiresAt = now.plus(properties.getBooking().getWaitlistOfferMinutes(), ChronoUnit.MINUTES);
        WaitlistEntry next = nextOpt.get();
        next.setStatus(WaitlistStatus.OFFERED);
        next.setOfferExpiresAt(offerExpiresAt);
        waitlistEntryRepository.saveAndFlush(next);
        return true;
    }

    @Transactional
    public boolean processNextExpiredOffer() {
        Instant now = Instant.now();
        Optional<WaitlistEntry> expiredOpt = waitlistEntryRepository.findNextExpiredOfferForUpdateSkipLocked(now);
        if (expiredOpt.isEmpty()) {
            return false;
        }

        WaitlistEntry expired = expiredOpt.get();
        expired.setStatus(WaitlistStatus.EXPIRED);
        expired.setResolvedAt(now);
        waitlistEntryRepository.saveAndFlush(expired);

        cascadeFreedSpot(expired.getTargetType(), expired.getTargetId(), expired.getRequestedSpots());
        return true;
    }

    private void cascadeFreedSpot(WaitlistTargetType targetType, Long targetId, int spots) {
        if (targetType == WaitlistTargetType.POOLED_SESSION) {
            handleFreedPooledSpots(targetId, spots);
            return;
        }

        Optional<Lobby> lobbyOpt = lobbyRepository.findByIdForUpdate(targetId);
        if (lobbyOpt.isEmpty()) {
            return;
        }
        Lobby lobby = lobbyOpt.get();
        Instant now = Instant.now();
        if ((lobby.getStatus() == LobbyStatus.OPEN || lobby.getStatus() == LobbyStatus.CONFIRMED)
                && lobby.getStartTime().isAfter(now)) {
            boolean offeredToNext = handleFreedLobbySpot(targetId);
            if (!offeredToNext && lobby.getCurrentPlayers() > 0) {
                lobby.setCurrentPlayers(lobby.getCurrentPlayers() - 1);
                lobbyRepository.save(lobby);
            }
        } else {
            if (lobby.getCurrentPlayers() > 0) {
                lobby.setCurrentPlayers(lobby.getCurrentPlayers() - 1);
                lobbyRepository.save(lobby);
            }
        }
    }

    private WaitlistEntryResponse toResponse(WaitlistEntry entry) {
        return new WaitlistEntryResponse(
                entry.getId(),
                entry.getUser().getId(),
                entry.getTargetType(),
                entry.getTargetId(),
                entry.getRequestedSpots(),
                entry.getStatus(),
                entry.getOfferExpiresAt(),
                entry.getResolvedAt(),
                entry.getCreatedAt());
    }
}
