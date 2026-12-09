package com.vamshi.HospitalManagementSystem.pharmacist.dtos;

import jakarta.validation.constraints.Pattern;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdatePharmacistProfileRequest {

    private String name;

    private String email;

    @Pattern(regexp = "^[0-9]{10}$", message = "Phone number must be 10 digits")
    private String phoneNumber;

    private String licenseNumber;
}
