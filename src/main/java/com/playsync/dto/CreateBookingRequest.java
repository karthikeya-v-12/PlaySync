package com.playsync.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record CreateBookingRequest(
        @NotNull Long resourceId,
        Instant startTime,
        Instant endTime,
        Long pooledSessionId,
        @Min(1) Integer spots,
        boolean holdOnly) {
}
