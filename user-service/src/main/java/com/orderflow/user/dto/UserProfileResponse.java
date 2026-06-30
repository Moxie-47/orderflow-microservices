package com.orderflow.user.dto;

import com.orderflow.user.model.User;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@AllArgsConstructor
public class UserProfileResponse {
    private UUID id;
    private String email;
    private String fullName;
    private String status;
    private LocalDateTime createdAt;

    public static UserProfileResponse from(User u) {
        return new UserProfileResponse(u.getId(), u.getEmail(), u.getFullName(),
                u.getStatus().name(), u.getCreatedAt());
    }
}
