package com.playsync.dto;

import com.playsync.entity.WaitlistStatus;
import com.playsync.entity.WaitlistTargetType;
import java.time.Instant;

public record WaitlistEntryResponse(
        Long id,
        Long userId,
        WaitlistTargetType targetType,
        Long targetId,
        Integer requestedSpots,
        WaitlistStatus status,
        Instant offerExpiresAt,
        Instant resolvedAt,
        Instant createdAt) {
}
