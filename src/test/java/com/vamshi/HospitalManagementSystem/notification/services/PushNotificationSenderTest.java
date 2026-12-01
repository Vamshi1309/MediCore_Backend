package com.vamshi.HospitalManagementSystem.notification.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;

import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.SendResponse;
import com.vamshi.HospitalManagementSystem.common.enums.ReportType;
import com.vamshi.HospitalManagementSystem.notification.NotificationType;
import com.vamshi.HospitalManagementSystem.notification.PushNotificationEvent;
import com.vamshi.HospitalManagementSystem.notification.repositories.DeviceRegistrationRepository;

class PushNotificationSenderTest {

    private FirebaseMessaging messaging;
    private ObjectProvider<FirebaseMessaging> provider;
    private DeviceRegistrationRepository repository;
    private PushNotificationSender sender;

    private final UUID userId = UUID.randomUUID();
    private final UUID entityId = UUID.randomUUID();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        messaging = mock(FirebaseMessaging.class);
        provider = mock(ObjectProvider.class);
        repository = mock(DeviceRegistrationRepository.class);
        when(provider.getIfAvailable()).thenReturn(messaging);
        sender = new PushNotificationSender(provider, repository);
    }

    private PushNotificationEvent event() {
        return new PushNotificationEvent(Set.of(userId), NotificationType.APPOINTMENT, entityId, "Title", "Body");
    }

    private static SendResponse failure(MessagingErrorCode code) {
        FirebaseMessagingException ex = mock(FirebaseMessagingException.class);
        when(ex.getMessagingErrorCode()).thenReturn(code);
        SendResponse response = mock(SendResponse.class);
        when(response.isSuccessful()).thenReturn(false);
        when(response.getException()).thenReturn(ex);
        return response;
    }

    private static SendResponse success() {
        SendResponse response = mock(SendResponse.class);
        when(response.isSuccessful()).thenReturn(true);
        return response;
    }

    @Test
    void sendsToAllDevicesAndPrunesOnlyUnregisteredOnes() throws Exception {
        when(repository.findInstallationIdsByUserIds(anyCollection()))
                .thenReturn(List.of("fid-ok", "fid-dead", "fid-flaky"));

        List<SendResponse> responses = List.of(
                success(),
                failure(MessagingErrorCode.UNREGISTERED),
                failure(MessagingErrorCode.UNAVAILABLE));
        BatchResponse batch = mock(BatchResponse.class);
        when(batch.getFailureCount()).thenReturn(2);
        when(batch.getResponses()).thenReturn(responses);
        when(messaging.sendEachForMulticast(any(MulticastMessage.class))).thenReturn(batch);

        sender.send(event());

        verify(messaging).sendEachForMulticast(any(MulticastMessage.class));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> stale = ArgumentCaptor.forClass(List.class);
        verify(repository).deleteByInstallationIds(stale.capture());
        assertThat(stale.getValue()).containsExactly("fid-dead");
    }

    @Test
    void doesNothingWhenFirebaseIsNotConfigured() {
        when(provider.getIfAvailable()).thenReturn(null);

        sender.send(event());

        verifyNoInteractions(repository);
    }

    @Test
    void skipsSendingWhenRecipientsHaveNoDevices() throws Exception {
        when(repository.findInstallationIdsByUserIds(anyCollection())).thenReturn(List.of());

        sender.send(event());

        verify(messaging, never()).sendEachForMulticast(any(MulticastMessage.class));
    }

    @Test
    void neverThrowsWhenFcmFails() throws Exception {
        when(repository.findInstallationIdsByUserIds(anyCollection())).thenReturn(List.of("fid"));
        when(messaging.sendEachForMulticast(any(MulticastMessage.class)))
                .thenThrow(new RuntimeException("network down"));

        sender.send(event()); // must not throw

        verify(repository, never()).deleteByInstallationIds(anyCollection());
    }

    @Test
    void mapsReportTypesToAppWireNames() {
        assertThat(NotificationType.forReport(ReportType.XRAY).wireName()).isEqualTo("radiology_report");
        assertThat(NotificationType.forReport(ReportType.ULTRASOUND).wireName()).isEqualTo("radiology_report");
        assertThat(NotificationType.forReport(ReportType.BLOOD_TEST).wireName()).isEqualTo("lab_report");
        assertThat(NotificationType.forReport(ReportType.URINE_TEST).wireName()).isEqualTo("lab_report");
    }
}
