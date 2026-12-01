package com.vamshi.HospitalManagementSystem.notification.services;

import com.vamshi.HospitalManagementSystem.notification.dtos.RegisterDeviceRequest;

public interface DeviceRegistrationService {

    void register(RegisterDeviceRequest request);

    void unregister(String installationId);
}
