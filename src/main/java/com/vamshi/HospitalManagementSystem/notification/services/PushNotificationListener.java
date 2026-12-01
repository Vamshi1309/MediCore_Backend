package com.vamshi.HospitalManagementSystem.notification.services;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.vamshi.HospitalManagementSystem.notification.PushNotificationEvent;

import lombok.RequiredArgsConstructor;

/**
 * Sends pushes only after the business transaction commits (so a rolled-back
 * appointment never notifies anyone), on a background thread (so FCM latency
 * or failures never affect the API response). fallbackExecution covers service
 * methods that do not run in a transaction.
 */
@Component
@RequiredArgsConstructor
public class PushNotificationListener {

    private final PushNotificationSender sender;

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void onPushNotification(PushNotificationEvent event) {
        sender.send(event);
    }
}
