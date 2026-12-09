package com.vamshi.HospitalManagementSystem.patient.dtos;

import jakarta.validation.constraints.Pattern;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdatePatientProfileRequest {

    private String name;
    private String email;
    @Pattern(regexp = "^[0-9]{10}$", message = "Phone number must be 10 digits")
    private String phoneNumber;
    private String dateOfBirth;
    private String bloodGroup;
    private String emergencyContact;
    private String insuranceInfo;
}