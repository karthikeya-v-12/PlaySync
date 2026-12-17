package com.playsync.dto;

import jakarta.validation.constraints.Size;

public record JoinLobbyRequest(
        @Size(max = 32) String inviteCode) {
}
