package com.playsync.dto;

import com.playsync.entity.AllocationMode;
import com.playsync.entity.BookingStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record BookingResponse(
        Long id,
        Long userId,
        Long resourceId,
        String resourceName,
        Long pooledSessionId,
        AllocationMode allocationMode,
        BookingStatus status,
        Instant startTime,
        Instant endTime,
        Instant bufferEndTime,
        Integer spots,
        BigDecimal totalPrice,
        Instant holdExpiresAt,
        Instant createdAt) {
}
