package com.playsync.dto;

import com.playsync.entity.WaitlistTargetType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record JoinWaitlistRequest(
        @NotNull WaitlistTargetType targetType,
        @NotNull Long targetId,
        @Size(max = 32) String inviteCode) {
}
