package com.playsync.dto;

import com.playsync.entity.AllocationMode;
import com.playsync.entity.Sport;
import java.math.BigDecimal;

public record ResourceResponse(
        Long id,
        Long venueId,
        String venueName,
        String name,
        Sport sport,
        AllocationMode allocationMode,
        Integer cleanupBufferMinutes,
        BigDecimal pricePerHour,
        boolean active) {
}
