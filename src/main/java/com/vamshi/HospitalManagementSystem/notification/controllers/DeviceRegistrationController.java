package com.vamshi.HospitalManagementSystem.notification.controllers;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.vamshi.HospitalManagementSystem.common.ApiResponse;
import com.vamshi.HospitalManagementSystem.notification.dtos.RegisterDeviceRequest;
import com.vamshi.HospitalManagementSystem.notification.services.DeviceRegistrationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/devices")
public class DeviceRegistrationController {

    private final DeviceRegistrationService deviceRegistrationService;

    @PostMapping
    public ResponseEntity<ApiResponse<Void>> registerDevice(
            @RequestBody @Valid RegisterDeviceRequest request) {

        deviceRegistrationService.register(request);
        return ResponseEntity.ok(ApiResponse.success("Device registered"));
    }

    @DeleteMapping("/{installationId}")
    public ResponseEntity<ApiResponse<Void>> unregisterDevice(
            @PathVariable String installationId) {

        deviceRegistrationService.unregister(installationId);
        return ResponseEntity.ok(ApiResponse.success("Device unregistered"));
    }
}
