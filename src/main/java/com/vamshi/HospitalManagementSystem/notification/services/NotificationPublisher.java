package com.vamshi.HospitalManagementSystem.notification.services;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.vamshi.HospitalManagementSystem.common.enums.Role;
import com.vamshi.HospitalManagementSystem.notification.NotificationType;
import com.vamshi.HospitalManagementSystem.notification.PushNotificationEvent;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;
import com.vamshi.HospitalManagementSystem.user.repositories.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Entry point for services that want to push a notification. Keep title/body
 * free of medical details; the app routes on type and id only.
 */
@Component
@RequiredArgsConstructor
public class NotificationPublisher {

    private final ApplicationEventPublisher eventPublisher;
    private final UserRepository userRepository;

    /**
     * Queues a push to the given users. The acting user is never notified about
     * their own action; null recipients are ignored.
     */
    public void notify(
            UserEntity actor,
            Collection<UUID> recipientUserIds,
            NotificationType type,
            UUID entityId,
            String title,
            String body) {

        Set<UUID> recipients = new LinkedHashSet<>();
        recipientUserIds.stream().filter(Objects::nonNull).forEach(recipients::add);
        if (actor != null) {
            recipients.remove(actor.getId());
        }
        if (recipients.isEmpty()) {
            return;
        }

        eventPublisher.publishEvent(new PushNotificationEvent(
                Set.copyOf(recipients), type, entityId, title, body));
    }

    /** Ids of all active users with the given role, e.g. every pharmacist. */
    public Set<UUID> activeUserIdsWithRole(Role role) {
        Set<UUID> ids = new LinkedHashSet<>();
        for (UserEntity user : userRepository.findAllByRole(role)) {
            if (!Boolean.FALSE.equals(user.getIsActive())) {
                ids.add(user.getId());
            }
        }
        return ids;
    }
}
