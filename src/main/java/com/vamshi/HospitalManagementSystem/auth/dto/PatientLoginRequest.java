package com.vamshi.HospitalManagementSystem.auth.dto;



import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder 
public class PatientLoginRequest {
    
    @NotBlank(message = "phoneNumber is required")
    private String phoneNumber;

    @NotBlank(message = "Password is required")
    @Size(min = 6, message = "Password must be of 6 Characters")
    private String password;
}
