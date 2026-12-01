package com.vamshi.HospitalManagementSystem.notification;

import java.util.Set;
import java.util.UUID;

/**
 * Published by services and delivered after the surrounding transaction
 * commits. Holds plain values only (no JPA entities) because it is handled on
 * another thread.
 */
public record PushNotificationEvent(
        Set<UUID> recipientUserIds,
        NotificationType type,
        UUID entityId,
        String title,
        String body) {
}
