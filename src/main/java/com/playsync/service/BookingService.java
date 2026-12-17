package com.playsync.service;

import com.playsync.config.PlaySyncProperties;
import com.playsync.dto.BookingResponse;
import com.playsync.dto.CreateBookingRequest;
import com.playsync.entity.AllocationMode;
import com.playsync.entity.Booking;
import com.playsync.entity.BookingStatus;
import com.playsync.entity.Resource;
import com.playsync.entity.User;
import com.playsync.exception.ConflictException;
import com.playsync.exception.ForbiddenOperationException;
import com.playsync.exception.ResourceNotFoundException;
import com.playsync.repository.BookingRepository;
import com.playsync.repository.LobbyRepository;
import com.playsync.repository.ResourceRepository;
import com.playsync.repository.UserRepository;
import com.playsync.security.AuthenticatedUserService;
import com.playsync.service.IdempotencyService.IdempotentResult;
import com.playsync.strategy.AllocationCommand;
import com.playsync.strategy.BookingAllocationStrategy;
import com.playsync.strategy.BookingAllocationStrategyResolver;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {

    private static final String CREATE_BOOKING_ENDPOINT = "POST:/api/v1/bookings";

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final ResourceRepository resourceRepository;
    private final LobbyRepository lobbyRepository;
    private final BookingAllocationStrategyResolver strategyResolver;
    private final AuthenticatedUserService authenticatedUserService;
    private final IdempotencyService idempotencyService;
    private final WaitlistService waitlistService;
    private final PlaySyncProperties properties;

    public BookingService(
            BookingRepository bookingRepository,
            UserRepository userRepository,
            ResourceRepository resourceRepository,
            LobbyRepository lobbyRepository,
            BookingAllocationStrategyResolver strategyResolver,
            AuthenticatedUserService authenticatedUserService,
            IdempotencyService idempotencyService,
            WaitlistService waitlistService,
            PlaySyncProperties properties) {
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.resourceRepository = resourceRepository;
        this.lobbyRepository = lobbyRepository;
        this.strategyResolver = strategyResolver;
        this.authenticatedUserService = authenticatedUserService;
        this.idempotencyService = idempotencyService;
        this.waitlistService = waitlistService;
        this.properties = properties;
    }

    @Transactional
    public IdempotentResult<BookingResponse> createBooking(CreateBookingRequest request, String idempotencyKey) {
        Long userId = authenticatedUserService.requireCurrentUserId();
        return idempotencyService.execute(
                userId,
                CREATE_BOOKING_ENDPOINT,
                idempotencyKey,
                request,
                201,
                BookingResponse.class,
                () -> executeCreateBooking(userId, request));
    }

    @Transactional
    public BookingResponse confirmBooking(Long bookingId) {
        Long userId = authenticatedUserService.requireCurrentUserId();
        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        if (!booking.getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You do not own this booking.");
        }
        if (booking.getStatus() != BookingStatus.HELD) {
            throw new ConflictException("Only HELD bookings can be confirmed. Current status: " + booking.getStatus());
        }
        Instant now = Instant.now();
        if (booking.getHoldExpiresAt() == null || !booking.getHoldExpiresAt().isAfter(now)) {
            throw new ConflictException("Booking hold has expired.");
        }

        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setHoldExpiresAt(null);
        Booking saved = bookingRepository.saveAndFlush(booking);
        return toBookingResponse(saved);
    }

    @Transactional
    public BookingResponse cancelBooking(Long bookingId) {
        Long userId = authenticatedUserService.requireCurrentUserId();
        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        if (!booking.getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You do not own this booking.");
        }
        if (lobbyRepository.existsByBookingId(bookingId)) {
            throw new ConflictException("Lobby bookings must be cancelled via the lobby cancel endpoint.");
        }
        if (booking.getStatus() != BookingStatus.HELD && booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new ConflictException("Booking cannot be cancelled in status: " + booking.getStatus());
        }

        booking.setStatus(BookingStatus.CANCELLED);
        booking.setHoldExpiresAt(null);
        Booking saved = bookingRepository.saveAndFlush(booking);

        if (saved.getAllocationMode() == AllocationMode.POOLED && saved.getPooledSession() != null) {
            waitlistService.handleFreedPooledSpots(saved.getPooledSession().getId(), saved.getSpots());
        }
        return toBookingResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getMyBookings() {
        Long userId = authenticatedUserService.requireCurrentUserId();
        List<Booking> bookings = bookingRepository.findByUserIdWithDetails(userId);
        List<BookingResponse> responses = new ArrayList<>();
        for (Booking booking : bookings) {
            responses.add(toBookingResponse(booking));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public BookingResponse getBooking(Long bookingId) {
        Long userId = authenticatedUserService.requireCurrentUserId();
        Booking booking = bookingRepository.findByIdWithDetails(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        if (!booking.getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You do not own this booking.");
        }
        return toBookingResponse(booking);
    }

    private BookingResponse executeCreateBooking(Long userId, CreateBookingRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found: " + userId));
        Resource resource = resourceRepository.findActiveByIdWithVenue(request.resourceId())
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found: " + request.resourceId()));

        int spots = 1;
        if (request.spots() != null) {
            spots = request.spots();
        }

        BookingStatus initialStatus;
        Instant holdExpiresAt;
        if (request.holdOnly()) {
            initialStatus = BookingStatus.HELD;
            holdExpiresAt = Instant.now().plus(properties.getBooking().getDefaultHoldMinutes(), ChronoUnit.MINUTES);
        } else {
            initialStatus = BookingStatus.CONFIRMED;
            holdExpiresAt = null;
        }

        BookingAllocationStrategy strategy = strategyResolver.resolve(resource.getAllocationMode());
        Booking saved = strategy.allocate(new AllocationCommand(
                user,
                resource,
                request.startTime(),
                request.endTime(),
                request.pooledSessionId(),
                spots,
                initialStatus,
                holdExpiresAt));
        return toBookingResponse(saved);
    }

    public static BookingResponse toBookingResponse(Booking booking) {
        Long pooledSessionId = null;
        if (booking.getPooledSession() != null) {
            pooledSessionId = booking.getPooledSession().getId();
        }
        return new BookingResponse(
                booking.getId(),
                booking.getUser().getId(),
                booking.getResource().getId(),
                booking.getResource().getName(),
                pooledSessionId,
                booking.getAllocationMode(),
                booking.getStatus(),
                booking.getStartTime(),
                booking.getEndTime(),
                booking.getBufferEndTime(),
                booking.getSpots(),
                booking.getTotalPrice(),
                booking.getHoldExpiresAt(),
                booking.getCreatedAt());
    }
}
