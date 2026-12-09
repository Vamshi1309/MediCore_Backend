package com.vamshi.HospitalManagementSystem.radiologist.dtos;

import jakarta.validation.constraints.Pattern;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateRadiologistProfileRequest {

    private String name;

    @Pattern(regexp = "^[0-9]{10}$", message = "Phone number must be 10 digits")
    private String phoneNumber;

    private String labSection;

    private String certification;

}
