package com.orderflow.user.service;

import com.orderflow.user.dto.UserEvent;
import com.orderflow.user.kafka.UserEventProducer;
import com.orderflow.user.model.UserStatus;
import com.orderflow.user.repository.UserRepository;
import com.orderflow.user.repository.UserSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Permanently purges DEACTIVATED accounts after the grace window expires.
 *
 * Instagram-style flow:
 *   DELETE /api/users/me  ->  status=DEACTIVATED, deactivatedAt=now
 *   Login within N days   ->  status=ACTIVE (account recovered)
 *   After N days (here)   ->  hard delete user + sessions, emit user.purged
 *
 * In production this should be guarded by ShedLock for multi-replica safety.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PurgeScheduler {

    private final UserRepository userRepository;
    private final UserSessionRepository sessionRepository;
    private final UserEventProducer userEventProducer;

    @Value("${account.grace-period-days:5}")
    private int gracePeriodDays;

    @Scheduled(cron = "0 0 2 * * *")   // 2 AM daily
    @Transactional
    public void purgeExpiredAccounts() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(gracePeriodDays);
        var expired = userRepository.findByStatusAndDeactivatedAtBefore(UserStatus.DEACTIVATED, cutoff);

        for (var user : expired) {
            log.info("Purging user {} (deactivated at {})", user.getId(), user.getDeactivatedAt());

            // Revoke all sessions first
            sessionRepository.findAllByUserId(user.getId()).forEach(sessionRepository::delete);

            userEventProducer.publishUserRegistered(
                    new UserEvent(user.getId(), user.getEmail(), user.getFullName(), "USER_PURGED"));

            // Hard delete
            userRepository.delete(user);
        }

        if (!expired.isEmpty()) {
            log.info("Purged {} expired accounts", expired.size());
        }
    }
}
