package com.vamshi.HospitalManagementSystem.notification.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vamshi.HospitalManagementSystem.common.utils.AuthUtil;
import com.vamshi.HospitalManagementSystem.notification.dtos.RegisterDeviceRequest;
import com.vamshi.HospitalManagementSystem.notification.entities.DeviceRegistrationEntity;
import com.vamshi.HospitalManagementSystem.notification.repositories.DeviceRegistrationRepository;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DeviceRegistrationServiceImpl implements DeviceRegistrationService {

    private static final String DEFAULT_PLATFORM = "ANDROID";

    private final DeviceRegistrationRepository deviceRegistrationRepository;
    private final AuthUtil authUtil;

    @Override
    @Transactional
    public void register(RegisterDeviceRequest request) {
        UserEntity me = authUtil.getLoggedInUser();
        String installationId = request.getInstallationId().strip();
        String platform = request.getPlatform() == null || request.getPlatform().isBlank()
                ? DEFAULT_PLATFORM
                : request.getPlatform().strip().toUpperCase();

        // Upsert: an installation belongs to whoever logged in on it last
        // (e.g. a shared phone whose previous session expired before it could unregister).
        DeviceRegistrationEntity device = deviceRegistrationRepository
                .findByInstallationId(installationId)
                .orElseGet(() -> DeviceRegistrationEntity.builder()
                        .installationId(installationId)
                        .build());

        device.setUser(me);
        device.setPlatform(platform);
        deviceRegistrationRepository.save(device);
    }

    @Override
    @Transactional
    public void unregister(String installationId) {
        UserEntity me = authUtil.getLoggedInUser();

        // Idempotent: unknown installation ids, or ones owned by another user, are ignored.
        deviceRegistrationRepository.findByInstallationId(installationId.strip())
                .filter(device -> device.getUser().getId().equals(me.getId()))
                .ifPresent(deviceRegistrationRepository::delete);
    }
}
