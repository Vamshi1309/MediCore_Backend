package com.vamshi.HospitalManagementSystem.patient.services;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vamshi.HospitalManagementSystem.common.enums.Role;
import com.vamshi.HospitalManagementSystem.common.utils.AuthUtil;
import com.vamshi.HospitalManagementSystem.common.utils.PhoneNumberGuard;
import com.vamshi.HospitalManagementSystem.exceptions.ResourceNotFoundException;
import com.vamshi.HospitalManagementSystem.patient.dtos.PatientProfileResponse;
import com.vamshi.HospitalManagementSystem.patient.dtos.UpdatePatientProfileRequest;
import com.vamshi.HospitalManagementSystem.patient.entities.PatientProfileEntity;
import com.vamshi.HospitalManagementSystem.patient.repositories.PatientProfileRepository;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;
import com.vamshi.HospitalManagementSystem.user.repositories.UserRepository;
import com.vamshi.HospitalManagementSystem.patient.dtos.PatientSummaryResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PatientServiceImpl implements PatientService {

    private final PatientProfileRepository patientRepository;
    private final UserRepository userRepository;
    private final AuthUtil authUtil;
    private final PhoneNumberGuard phoneNumberGuard;

    @Override
    public PatientProfileResponse getMyProfile() {

        UserEntity user = authUtil.getLoggedInUser();

        PatientProfileEntity patient = patientRepository
                .findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Patient profile not found"));

        return mapToResponse(patient);
    }

    @Transactional
    @Override
    public PatientProfileResponse updateMyProfile(
            UpdatePatientProfileRequest request) {

        UserEntity user = authUtil.getLoggedInUser();

        PatientProfileEntity patient = patientRepository
                .findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Patient profile not found"));

        if (request.getName() != null)
            user.setName(request.getName());

        if (request.getEmail() != null)
            user.setEmail(request.getEmail());

        phoneNumberGuard.changePhone(user, request.getPhoneNumber());

        if (request.getDateOfBirth() != null)
            patient.setDateOfBirth(request.getDateOfBirth());

        if (request.getBloodGroup() != null)
            patient.setBloodGroup(request.getBloodGroup());

        if (request.getEmergencyContact() != null)
            patient.setEmergencyContact(
                    request.getEmergencyContact());

        if (request.getInsuranceInfo() != null)
            patient.setInsuranceInfo(request.getInsuranceInfo());

        userRepository.save(user);
        PatientProfileEntity saved = patientRepository
                .save(patient);

        return mapToResponse(saved);
    }

    @Override
    public List<PatientSummaryResponse> getAllPatients() {
        return userRepository.findByRole(Role.PATIENT)
                .stream()
                .map(u -> PatientSummaryResponse.builder()
                        .userId(u.getId())
                        .name(u.getName())
                        .phoneNumber(u.getPhoneNumber())
                        .email(u.getEmail())
                        .isActive(u.getIsActive())
                        .createdAt(u.getCreatedAt())
                        .build())
                .toList();
    }

    private PatientProfileResponse mapToResponse(
            PatientProfileEntity patient) {
        return PatientProfileResponse.builder()
                .userId(patient.getUser().getId())
                .name(patient.getUser().getName())
                .email(patient.getUser().getEmail())
                .phoneNumber(patient.getUser().getPhoneNumber())
                .dateOfBirth(patient.getDateOfBirth())
                .bloodGroup(patient.getBloodGroup())
                .emergencyContact(patient.getEmergencyContact())
                .insuranceInfo(patient.getInsuranceInfo())
                .build();
    }
}