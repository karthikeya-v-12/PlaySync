package com.playsync.service;

import com.playsync.config.PlaySyncProperties;
import com.playsync.dto.AuthResponse;
import com.playsync.dto.LoginRequest;
import com.playsync.dto.PlayerProfileResponse;
import com.playsync.dto.RegisterRequest;
import com.playsync.entity.User;
import com.playsync.exception.ConflictException;
import com.playsync.exception.UnauthorizedException;
import com.playsync.repository.UserRepository;
import com.playsync.security.JwtTokenService;
import java.util.Locale;
import java.util.Set;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final PlaySyncProperties properties;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService,
            PlaySyncProperties properties) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.properties = properties;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("An account with email '" + normalizedEmail + "' already exists.");
        }

        String passwordHash = passwordEncoder.encode(request.password());
        User user = new User(
                request.firstName().trim(),
                request.lastName().trim(),
                normalizedEmail,
                passwordHash,
                request.skillLevel(),
                request.preferredSports(),
                request.latitude(),
                request.longitude());

        User saved = userRepository.saveAndFlush(user);
        String token = jwtTokenService.generateToken(saved);
        return new AuthResponse(
                token,
                "Bearer",
                properties.getJwt().getExpirationSeconds(),
                toPlayerProfileResponse(saved));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password."));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password.");
        }

        String token = jwtTokenService.generateToken(user);
        return new AuthResponse(
                token,
                "Bearer",
                properties.getJwt().getExpirationSeconds(),
                toPlayerProfileResponse(user));
    }

    public static PlayerProfileResponse toPlayerProfileResponse(User user) {
        return new PlayerProfileResponse(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getSkillLevel(),
                Set.copyOf(user.getPreferredSports()),
                user.getLatitude(),
                user.getLongitude(),
                user.getCreatedAt());
    }
}
