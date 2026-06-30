package com.orderflow.user.controller;

import com.orderflow.user.dto.UserProfileResponse;
import com.orderflow.user.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class UserController {

    private final AuthService authService;

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> me(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(UserProfileResponse.from(authService.getProfile(userId)));
    }

    /**
     * Soft-delete: starts the 5-day grace window.
     * User can recover by logging in during that window.
     */
    @DeleteMapping("/me")
    public ResponseEntity<Void> deactivate(@AuthenticationPrincipal UUID userId) {
        authService.deactivateAccount(userId);
        return ResponseEntity.noContent().build();
    }
}
