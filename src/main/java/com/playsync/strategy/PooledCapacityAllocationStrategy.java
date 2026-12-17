package com.playsync.strategy;

import com.playsync.entity.AllocationMode;
import com.playsync.entity.Booking;
import com.playsync.entity.PooledSession;
import com.playsync.entity.PooledSessionStatus;
import com.playsync.exception.BadRequestException;
import com.playsync.exception.ConflictException;
import com.playsync.exception.ResourceNotFoundException;
import com.playsync.repository.BookingRepository;
import com.playsync.repository.PooledSessionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class PooledCapacityAllocationStrategy implements BookingAllocationStrategy {

    private final PooledSessionRepository pooledSessionRepository;
    private final BookingRepository bookingRepository;

    public PooledCapacityAllocationStrategy(
            PooledSessionRepository pooledSessionRepository,
            BookingRepository bookingRepository) {
        this.pooledSessionRepository = pooledSessionRepository;
        this.bookingRepository = bookingRepository;
    }

    @Override
    public AllocationMode supports() {
        return AllocationMode.POOLED;
    }

    @Override
    public Booking allocate(AllocationCommand command) {
        Long sessionId = command.pooledSessionId();
        if (sessionId == null) {
            throw new BadRequestException("pooledSessionId is required for POOLED resources.");
        }
        if (command.spots() < 1) {
            throw new BadRequestException("spots must be at least 1.");
        }

        PooledSession session = pooledSessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Pooled session not found: " + sessionId));

        if (!session.getResource().getId().equals(command.resource().getId())) {
            throw new BadRequestException("Pooled session does not belong to the specified resource.");
        }
        if (session.getStatus() != PooledSessionStatus.OPEN) {
            throw new ConflictException("Pooled session is no longer open for booking.");
        }
        if (!session.getStartTime().isAfter(Instant.now())) {
            throw new BadRequestException("Cannot book a pooled session that has already started.");
        }

        int updatedRows = pooledSessionRepository.reserveSpotsAtomically(session.getId(), command.spots());
        if (updatedRows == 0) {
            throw new ConflictException("Insufficient remaining capacity in pooled session " + session.getId() + ".");
        }

        BigDecimal totalPrice = session.getPricePerSpot()
                .multiply(BigDecimal.valueOf(command.spots()))
                .setScale(2, RoundingMode.HALF_UP);

        Booking booking = new Booking(
                command.user(),
                command.resource(),
                session,
                AllocationMode.POOLED,
                command.initialStatus(),
                session.getStartTime(),
                session.getEndTime(),
                session.getEndTime(),
                command.spots(),
                totalPrice,
                command.holdExpiresAt());

        return bookingRepository.saveAndFlush(booking);
    }
}
