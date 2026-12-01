package com.vamshi.HospitalManagementSystem.notification.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RegisterDeviceRequest {

    /** Firebase Installation ID (FID) of this app installation. */
    @NotBlank(message = "installationId is required")
    @Size(max = 255, message = "installationId is too long")
    private String installationId;

    /** e.g. ANDROID, IOS, WEB. Defaults to ANDROID. */
    @Size(max = 20, message = "platform is too long")
    private String platform;
}
