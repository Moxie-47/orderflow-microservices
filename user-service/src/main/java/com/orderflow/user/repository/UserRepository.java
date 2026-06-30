package com.orderflow.user.repository;

import com.orderflow.user.model.User;
import com.orderflow.user.model.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    List<User> findByStatusAndDeactivatedAtBefore(UserStatus status, LocalDateTime cutoff);
}
