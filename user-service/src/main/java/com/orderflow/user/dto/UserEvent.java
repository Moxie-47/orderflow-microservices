package com.orderflow.user.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserEvent {
    private UUID userId;
    private String email;
    private String fullName;
    private String eventType; // USER_REGISTERED, USER_DEACTIVATED, USER_REACTIVATED
}
