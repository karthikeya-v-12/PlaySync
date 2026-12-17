package com.playsync.dto;

import com.playsync.entity.AllocationMode;
import com.playsync.entity.BookingStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record ResourceAvailabilityResponse(
        Long resourceId,
        String resourceName,
        AllocationMode allocationMode,
        LocalDate date,
        LocalTime venueOpeningTime,
        LocalTime venueClosingTime,
        Integer cleanupBufferMinutes,
        List<BlockedWindow> blockedWindows,
        List<PooledSessionResponse> pooledSessions) {

    public record BlockedWindow(
            Instant startTime,
            Instant endTime,
            Instant bufferEndTime,
            BookingStatus status) {
    }
}
