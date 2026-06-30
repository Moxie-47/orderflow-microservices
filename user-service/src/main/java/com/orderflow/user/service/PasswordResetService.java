package com.orderflow.user.service;

import com.orderflow.user.model.PasswordResetToken;
import com.orderflow.user.repository.PasswordResetTokenRepository;
import com.orderflow.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final JavaMailSender mailSender;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Value("${spring.mail.username}")
    private String fromEmail;

    @Transactional
    public void requestReset(String email) {
        userRepository.findByEmail(email).ifPresent(user -> {
            String rawToken = UUID.randomUUID().toString();
            String hash = sha256(rawToken);

            PasswordResetToken token = new PasswordResetToken();
            token.setUserId(user.getId());
            token.setTokenHash(hash);
            token.setExpiresAt(LocalDateTime.now().plusMinutes(15));
            tokenRepository.save(token);

            String resetLink = frontendUrl + "/reset-password?token=" + rawToken;
            sendResetEmail(email, user.getFullName(), resetLink);
            log.info("Password reset requested for userId={}", user.getId());
        });
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        String hash = sha256(rawToken);
        PasswordResetToken token = tokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new AuthException("Invalid or expired reset token"));

        if (token.isUsed() || token.isExpired()) {
            throw new AuthException("Invalid or expired reset token");
        }

        userRepository.findById(token.getUserId()).ifPresent(user -> {
            user.setPasswordHash(passwordEncoder.encode(newPassword));
            user.setUpdatedAt(LocalDateTime.now());
            userRepository.save(user);
        });

        token.setUsed(true);
        tokenRepository.save(token);
        log.info("Password reset completed for userId={}", token.getUserId());
    }

    private void sendResetEmail(String to, String name, String resetLink) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(fromEmail);
            msg.setTo(to);
            msg.setSubject("Reset your OrderFlow password");
            msg.setText("Hi " + name + ",\n\n"
                    + "Click the link below to reset your password. It expires in 15 minutes.\n\n"
                    + resetLink + "\n\n"
                    + "If you didn't request this, ignore this email.");
            mailSender.send(msg);
        } catch (Exception e) {
            log.error("Failed to send reset email to {}: {}", to, e.getMessage());
        }
    }

    private static String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
