package com.playsync.strategy;

import com.playsync.entity.BookingStatus;
import com.playsync.entity.Resource;
import com.playsync.entity.User;
import java.time.Instant;

public record AllocationCommand(
        User user,
        Resource resource,
        Instant startTime,
        Instant endTime,
        Long pooledSessionId,
        int spots,
        BookingStatus initialStatus,
        Instant holdExpiresAt) {
}
