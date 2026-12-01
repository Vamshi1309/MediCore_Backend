package com.vamshi.HospitalManagementSystem.notification;

import com.vamshi.HospitalManagementSystem.common.enums.ReportType;

/**
 * Value of the {@code type} data key in a push payload. The wire names must
 * match the app's {@code NotificationType} (notification_payload.dart).
 */
public enum NotificationType {
    APPOINTMENT("appointment"),
    LAB_REPORT("lab_report"),
    RADIOLOGY_REPORT("radiology_report"),
    PRESCRIPTION("prescription"),
    INVENTORY("inventory"),
    GENERAL("general");

    private final String wireName;

    NotificationType(String wireName) {
        this.wireName = wireName;
    }

    public String wireName() {
        return wireName;
    }

    public static NotificationType forReport(ReportType reportType) {
        if (reportType == null) {
            return LAB_REPORT;
        }
        return switch (reportType) {
            case XRAY, MRI, CT_SCAN, ULTRASOUND -> RADIOLOGY_REPORT;
            case BLOOD_TEST, URINE_TEST -> LAB_REPORT;
        };
    }
}
