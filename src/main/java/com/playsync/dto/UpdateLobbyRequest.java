package com.playsync.dto;

import com.playsync.entity.SkillLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateLobbyRequest(
        @NotBlank @Size(max = 150) String title,
        @NotNull SkillLevel skillLevel,
        boolean isPublic,
        @Size(min = 4, max = 32) String inviteCode) {
}
