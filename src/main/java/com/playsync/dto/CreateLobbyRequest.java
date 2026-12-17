package com.playsync.dto;

import com.playsync.entity.SkillLevel;
import com.playsync.entity.Sport;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record CreateLobbyRequest(
        @NotNull Long resourceId,
        @NotBlank @Size(max = 150) String title,
        @NotNull Sport sport,
        @NotNull SkillLevel skillLevel,
        @NotNull @Min(2) @Max(50) Integer maxPlayers,
        @NotNull @Min(2) @Max(50) Integer minQuorum,
        @Min(5) @Max(180) Integer holdMinutes,
        boolean isPublic,
        @Size(min = 4, max = 32) String inviteCode,
        Instant startTime,
        Instant endTime,
        Long pooledSessionId) {
}
