package com.orderflow.user.service;

import com.orderflow.user.dto.*;
import com.orderflow.user.kafka.UserEventProducer;
import com.orderflow.user.model.User;
import com.orderflow.user.model.UserSession;
import com.orderflow.user.model.UserStatus;
import com.orderflow.user.repository.UserRepository;
import com.orderflow.user.repository.UserSessionRepository;
import com.orderflow.user.security.TokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final UserSessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final UserEventProducer userEventProducer;

    @Transactional
    public AuthResponse signup(SignupRequest req, String userAgent, String ip) {
        if (userRepository.existsByEmail(req.getEmail())) {
            throw new AuthException("Email already registered");
        }
        User user = new User();
        user.setEmail(req.getEmail());
        user.setFullName(req.getFullName());
        user.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        User saved = userRepository.save(user);

        userEventProducer.publishUserRegistered(
                new UserEvent(saved.getId(), saved.getEmail(), saved.getFullName(), "USER_REGISTERED"));

        return tokenService.issueTokens(saved, userAgent, ip);
    }

    @Transactional
    public AuthResponse login(LoginRequest req, String userAgent, String ip) {
        User user = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new AuthException("Invalid email or password"));

        if (!passwordEncoder.matches(req.getPassword(), user.getPasswordHash())) {
            throw new AuthException("Invalid email or password");
        }

        // Account recovery: logging in within the grace window reactivates the account
        if (user.getStatus() == UserStatus.DEACTIVATED) {
            user.setStatus(UserStatus.ACTIVE);
            user.setDeactivatedAt(null);
            user.setUpdatedAt(LocalDateTime.now());
            userRepository.save(user);
        }

        return tokenService.issueTokens(user, userAgent, ip);
    }

    @Transactional
    public AuthResponse refresh(String refreshToken, String userAgent, String ip) {
        String hash = tokenService.sha256(refreshToken);
        UserSession session = sessionRepository.findByRefreshTokenHash(hash)
                .orElseThrow(() -> new AuthException("Invalid refresh token"));

        if (session.isRevoked() || session.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new AuthException("Refresh token expired or revoked");
        }

        User user = userRepository.findById(session.getUserId())
                .orElseThrow(() -> new AuthException("User not found"));

        // Rotate: revoke the old session, issue a fresh pair
        session.setRevoked(true);
        sessionRepository.save(session);

        return tokenService.issueTokens(user, userAgent, ip);
    }

    @Transactional
    public void logout(String refreshToken) {
        String hash = tokenService.sha256(refreshToken);
        sessionRepository.findByRefreshTokenHash(hash).ifPresent(s -> {
            s.setRevoked(true);
            sessionRepository.save(s);
        });
    }

    public User getProfile(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new AuthException("User not found"));
    }

    /**
     * Soft-delete: mark DEACTIVATED instead of removing.
     * User has a 5-day grace window to log back in and recover.
     * After grace window, PurgeScheduler permanently removes the account.
     */
    @Transactional
    public void deactivateAccount(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AuthException("User not found"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new AuthException("Account is not active");
        }
        user.setStatus(UserStatus.DEACTIVATED);
        user.setDeactivatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);

        // Revoke all active sessions immediately
        sessionRepository.findAllByUserId(userId).forEach(s -> {
            s.setRevoked(true);
            sessionRepository.save(s);
        });

        userEventProducer.publishUserRegistered(
                new UserEvent(user.getId(), user.getEmail(), user.getFullName(), "USER_DEACTIVATED"));
    }
}
