package com.playsync.dto;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        PlayerProfileResponse player) {
}
