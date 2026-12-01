package com.vamshi.HospitalManagementSystem.notification.services;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.Notification;
import com.google.firebase.messaging.SendResponse;
import com.vamshi.HospitalManagementSystem.notification.PushNotificationEvent;
import com.vamshi.HospitalManagementSystem.notification.repositories.DeviceRegistrationRepository;

/**
 * Sends a push notification to every registered device (FID) of the
 * recipients, and removes devices that FCM reports as no longer registered.
 *
 * Payload contract (see the app's notification_payload.dart):
 * - notification block (title/body) so the OS shows it in background/killed state
 * - data: "type" (wire name) and "id" (entity UUID), identifiers only
 * - Android: high priority, channel "medicore_default"
 */
@Service
public class PushNotificationSender {

    private static final Logger log = LoggerFactory.getLogger(PushNotificationSender.class);

    /** FCM limit for one multicast request. */
    private static final int MAX_FIDS_PER_REQUEST = 500;
    private static final String ANDROID_CHANNEL_ID = "medicore_default";
    private static final String ANDROID_ICON = "ic_stat_notification";

    /** Errors that mean the FID itself is dead and should be forgotten. */
    private static final Set<MessagingErrorCode> STALE_DEVICE_ERRORS = Set.of(
            MessagingErrorCode.UNREGISTERED,
            MessagingErrorCode.SENDER_ID_MISMATCH);

    private final ObjectProvider<FirebaseMessaging> firebaseMessaging;
    private final DeviceRegistrationRepository deviceRegistrationRepository;

    public PushNotificationSender(
            ObjectProvider<FirebaseMessaging> firebaseMessaging,
            DeviceRegistrationRepository deviceRegistrationRepository) {
        this.firebaseMessaging = firebaseMessaging;
        this.deviceRegistrationRepository = deviceRegistrationRepository;
    }

    /** Never throws: push delivery is best effort. */
    public void send(PushNotificationEvent event) {
        FirebaseMessaging messaging = firebaseMessaging.getIfAvailable();
        if (messaging == null) {
            log.warn("Push skipped ({}): Firebase is not configured", event.type().wireName());
            return;
        }
        if (event.recipientUserIds().isEmpty()) {
            log.debug("Push skipped ({}): no recipients", event.type().wireName());
            return;
        }

        try {
            List<String> fids = deviceRegistrationRepository
                    .findInstallationIdsByUserIds(event.recipientUserIds())
                    .stream()
                    .distinct()
                    .toList();
            if (fids.isEmpty()) {
                log.info("Push skipped ({}): no registered devices for {} recipient(s)",
                        event.type().wireName(), event.recipientUserIds().size());
                return;
            }

            List<String> stale = new ArrayList<>();
            for (int from = 0; from < fids.size(); from += MAX_FIDS_PER_REQUEST) {
                List<String> chunk = fids.subList(from, Math.min(from + MAX_FIDS_PER_REQUEST, fids.size()));
                stale.addAll(sendChunk(messaging, event, chunk));
            }

            if (!stale.isEmpty()) {
                deviceRegistrationRepository.deleteByInstallationIds(stale);
                log.info("Removed {} unregistered device(s)", stale.size());
            }
        } catch (Exception e) {
            log.error("Push notification ({}) failed: {}", event.type().wireName(), e.getMessage(), e);
        }
    }

    private List<String> sendChunk(FirebaseMessaging messaging, PushNotificationEvent event, List<String> fids)
            throws FirebaseMessagingException {

        BatchResponse batch = messaging.sendEachForMulticast(buildMessage(event, fids));
        log.info("Push sent ({}): {} success, {} failure of {} device(s)",
                event.type().wireName(), batch.getSuccessCount(), batch.getFailureCount(), fids.size());

        List<String> stale = new ArrayList<>();
        if (batch.getFailureCount() == 0) {
            return stale;
        }

        // Responses are in the same order as the FIDs that were added.
        List<SendResponse> responses = batch.getResponses();
        for (int i = 0; i < responses.size(); i++) {
            SendResponse response = responses.get(i);
            if (response.isSuccessful()) {
                continue;
            }
            FirebaseMessagingException error = response.getException();
            MessagingErrorCode code = error != null ? error.getMessagingErrorCode() : null;
            if (code != null && STALE_DEVICE_ERRORS.contains(code)) {
                stale.add(fids.get(i));
            } else {
                log.warn("Push to a device failed ({}): {}", code,
                        error != null ? error.getMessage() : "unknown error");
            }
        }
        return stale;
    }

    private MulticastMessage buildMessage(PushNotificationEvent event, List<String> fids) {
        MulticastMessage.Builder builder = MulticastMessage.builder()
                .addAllFids(fids)
                .setNotification(Notification.builder()
                        .setTitle(event.title())
                        .setBody(event.body())
                        .build())
                .setAndroidConfig(AndroidConfig.builder()
                        .setPriority(AndroidConfig.Priority.HIGH)
                        .setNotification(AndroidNotification.builder()
                                .setChannelId(ANDROID_CHANNEL_ID)
                                .setIcon(ANDROID_ICON)
                                .build())
                        .build())
                .putData("type", event.type().wireName());

        if (event.entityId() != null) {
            builder.putData("id", event.entityId().toString());
        }
        return builder.build();
    }
}
