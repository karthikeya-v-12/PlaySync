package com.playsync.service;

import com.playsync.dto.PlayerProfileResponse;
import com.playsync.dto.UpdatePlayerProfileRequest;
import com.playsync.entity.User;
import com.playsync.exception.ResourceNotFoundException;
import com.playsync.repository.UserRepository;
import com.playsync.security.AuthenticatedUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlayerService {

    private final UserRepository userRepository;
    private final AuthenticatedUserService authenticatedUserService;

    public PlayerService(UserRepository userRepository, AuthenticatedUserService authenticatedUserService) {
        this.userRepository = userRepository;
        this.authenticatedUserService = authenticatedUserService;
    }

    @Transactional(readOnly = true)
    public PlayerProfileResponse getMyProfile() {
        Long userId = authenticatedUserService.requireCurrentUserId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found: " + userId));
        return AuthService.toPlayerProfileResponse(user);
    }

    @Transactional
    public PlayerProfileResponse updateMyProfile(UpdatePlayerProfileRequest request) {
        Long userId = authenticatedUserService.requireCurrentUserId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found: " + userId));

        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setSkillLevel(request.skillLevel());
        user.setPreferredSports(request.preferredSports());
        user.setLatitude(request.latitude());
        user.setLongitude(request.longitude());

        User saved = userRepository.save(user);
        return AuthService.toPlayerProfileResponse(saved);
    }
}
