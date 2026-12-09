package com.vamshi.HospitalManagementSystem.doctor.dtos;

import jakarta.validation.constraints.Pattern;

import lombok.Data;

@Data
public class UpdateDoctorProfileRequest {
    private String name;
    private String email;
    @Pattern(regexp = "^[0-9]{10}$", message = "Phone number must be 10 digits")
    private String phoneNumber;
    private String specialization;
    private String qualification;
    private Integer experienceInYears;
    private String availabilityJson;
}
