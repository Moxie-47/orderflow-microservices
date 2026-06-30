package com.orderflow.user.security;

import com.orderflow.user.dto.AuthResponse;
import com.orderflow.user.model.User;
import com.orderflow.user.model.UserSession;
import com.orderflow.user.repository.UserSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Issues access + refresh tokens. Refresh tokens are opaque random strings stored
 * only as SHA-256 hashes (so a DB leak does not expose usable tokens).
 */
@Service
@RequiredArgsConstructor
public class TokenService {

    private final JwtService jwtService;
    private final UserSessionRepository sessionRepository;

    @Value("${jwt.access-token-expiration-ms}")
    private long accessExpirationMs;

    @Value("${jwt.refresh-token-expiration-ms}")
    private long refreshExpirationMs;

    private final java.security.SecureRandom random = new java.security.SecureRandom();

    public AuthResponse issueTokens(User user, String userAgent, String ip) {
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getEmail());
        String refreshToken = generateRefreshToken();

        UserSession session = new UserSession();
        session.setUserId(user.getId());
        session.setRefreshTokenHash(sha256(refreshToken));
        session.setUserAgent(userAgent);
        session.setIp(ip);
        session.setExpiresAt(LocalDateTime.now().plusNanos(refreshExpirationMs * 1_000_000));
        sessionRepository.save(session);

        return new AuthResponse(accessToken, refreshToken, "Bearer", accessExpirationMs);
    }

    public String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private String generateRefreshToken() {
        byte[] bytes = new byte[48];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
