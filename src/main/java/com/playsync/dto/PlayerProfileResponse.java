package com.playsync.dto;

import com.playsync.entity.SkillLevel;
import com.playsync.entity.Sport;
import java.time.Instant;
import java.util.Set;

public record PlayerProfileResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        SkillLevel skillLevel,
        Set<Sport> preferredSports,
        Double latitude,
        Double longitude,
        Instant createdAt) {
}
