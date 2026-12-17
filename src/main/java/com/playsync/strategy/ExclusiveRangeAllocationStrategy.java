package com.playsync.strategy;

import com.playsync.entity.AllocationMode;
import com.playsync.entity.Booking;
import com.playsync.entity.Resource;
import com.playsync.entity.Venue;
import com.playsync.exception.BadRequestException;
import com.playsync.repository.BookingRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import org.springframework.stereotype.Component;

@Component
public class ExclusiveRangeAllocationStrategy implements BookingAllocationStrategy {

    private static final BigDecimal SECONDS_PER_HOUR = BigDecimal.valueOf(3600);

    private final BookingRepository bookingRepository;

    public ExclusiveRangeAllocationStrategy(BookingRepository bookingRepository) {
        this.bookingRepository = bookingRepository;
    }

    @Override
    public AllocationMode supports() {
        return AllocationMode.EXCLUSIVE;
    }

    @Override
    public Booking allocate(AllocationCommand command) {
        if (command.pooledSessionId() != null) {
            throw new BadRequestException("pooledSessionId must not be specified for EXCLUSIVE resources.");
        }
        if (command.spots() != 1) {
            throw new BadRequestException("EXCLUSIVE resource bookings must request exactly 1 unit.");
        }
        Instant startTime = command.startTime();
        Instant endTime = command.endTime();
        if (startTime == null || endTime == null) {
            throw new BadRequestException("startTime and endTime are required for EXCLUSIVE resources.");
        }
        if (!endTime.isAfter(startTime)) {
            throw new BadRequestException("endTime must be strictly after startTime.");
        }
        if (!startTime.isAfter(Instant.now())) {
            throw new BadRequestException("startTime must be in the future.");
        }

        Resource resource = command.resource();
        validateVenueOperatingHours(resource.getVenue(), startTime, endTime);

        BigDecimal pricePerHour = resource.getPricePerHour();
        if (pricePerHour == null) {
            throw new IllegalStateException("EXCLUSIVE resource " + resource.getId() + " has no configured pricePerHour.");
        }

        long durationSeconds = Duration.between(startTime, endTime).getSeconds();
        BigDecimal totalPrice = pricePerHour
                .multiply(BigDecimal.valueOf(durationSeconds))
                .divide(SECONDS_PER_HOUR, 2, RoundingMode.HALF_UP);

        Instant bufferEndTime = endTime.plus(Duration.ofMinutes(resource.getCleanupBufferMinutes()));

        Booking booking = new Booking(
                command.user(),
                resource,
                null,
                AllocationMode.EXCLUSIVE,
                command.initialStatus(),
                startTime,
                endTime,
                bufferEndTime,
                1,
                totalPrice,
                command.holdExpiresAt());

        return bookingRepository.saveAndFlush(booking);
    }

    private void validateVenueOperatingHours(Venue venue, Instant startTime, Instant endTime) {
        ZonedDateTime startUtc = startTime.atZone(ZoneOffset.UTC);
        ZonedDateTime endUtc = endTime.atZone(ZoneOffset.UTC);
        LocalDate startDate = startUtc.toLocalDate();
        LocalDate endDate = endUtc.toLocalDate();

        LocalTime startLocal = startUtc.toLocalTime();
        LocalTime endLocal = endUtc.toLocalTime();

        if (!startDate.equals(endDate)) {
            if (!(endDate.equals(startDate.plusDays(1)) && endLocal.equals(LocalTime.MIDNIGHT))) {
                throw new BadRequestException("Bookings cannot span across multiple days.");
            }
            if (startLocal.isBefore(venue.getOpeningTime())) {
                throw new BadRequestException("Booking startTime is outside venue operating hours.");
            }
            return;
        }

        if (startLocal.isBefore(venue.getOpeningTime()) || endLocal.isAfter(venue.getClosingTime())) {
            throw new BadRequestException(
                    "Booking window must fall within venue operating hours ("
                            + venue.getOpeningTime()
                            + " to "
                            + venue.getClosingTime()
                            + " UTC).");
        }
    }
}
