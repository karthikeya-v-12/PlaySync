package com.playsync.controller;

import com.playsync.config.OpenApiConfig;
import com.playsync.dto.PlayerProfileResponse;
import com.playsync.dto.UpdatePlayerProfileRequest;
import com.playsync.service.PlayerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/players")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
@Tag(name = "Players", description = "Authenticated player profile management")
public class PlayerController {

    private final PlayerService playerService;

    public PlayerController(PlayerService playerService) {
        this.playerService = playerService;
    }

    @GetMapping("/me")
    @Operation(summary = "Get the authenticated player's profile")
    public ResponseEntity<PlayerProfileResponse> getMyProfile() {
        return ResponseEntity.ok(playerService.getMyProfile());
    }

    @PutMapping("/me")
    @Operation(summary = "Update the authenticated player's profile")
    public ResponseEntity<PlayerProfileResponse> updateMyProfile(
            @Valid @RequestBody UpdatePlayerProfileRequest request) {
        return ResponseEntity.ok(playerService.updateMyProfile(request));
    }
}
