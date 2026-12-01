package com.vamshi.HospitalManagementSystem.notification;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Small formatting helpers for push notification text. */
public final class NotificationText {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH);

    private NotificationText() {
    }

    /** e.g. "12 Dec, 10:30 AM"; empty-safe. */
    public static String when(LocalDateTime dateTime) {
        return dateTime == null ? "" : dateTime.format(WHEN);
    }

    /** " on 12 Dec, 10:30 AM", or "" when the time is unknown. */
    public static String onWhen(LocalDateTime dateTime) {
        return dateTime == null ? "" : " on " + when(dateTime);
    }
}
