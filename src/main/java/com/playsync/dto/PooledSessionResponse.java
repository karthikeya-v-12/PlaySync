package com.playsync.dto;

import com.playsync.entity.PooledSessionStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record PooledSessionResponse(
        Long id,
        Long resourceId,
        String resourceName,
        String title,
        Instant startTime,
        Instant endTime,
        Integer maxCapacity,
        Integer bookedSpots,
        Integer remainingSpots,
        BigDecimal pricePerSpot,
        PooledSessionStatus status) {
}
