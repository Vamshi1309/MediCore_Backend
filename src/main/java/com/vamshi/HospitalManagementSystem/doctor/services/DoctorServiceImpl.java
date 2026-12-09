package com.vamshi.HospitalManagementSystem.doctor.services;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vamshi.HospitalManagementSystem.doctor.dtos.DoctorProfileResponse;
import com.vamshi.HospitalManagementSystem.common.utils.AuthUtil;
import com.vamshi.HospitalManagementSystem.common.utils.PhoneNumberGuard;
import com.vamshi.HospitalManagementSystem.doctor.dtos.UpdateDoctorProfileRequest;
import com.vamshi.HospitalManagementSystem.doctor.entities.DoctorProfileEntity;
import com.vamshi.HospitalManagementSystem.doctor.repositories.DoctorProfileRepository;
import com.vamshi.HospitalManagementSystem.exceptions.ResourceNotFoundException;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;
import com.vamshi.HospitalManagementSystem.user.repositories.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DoctorServiceImpl implements DoctorService {

    private final DoctorProfileRepository doctorRepository;

    private final UserRepository userRepository;

    private static final Logger log = LoggerFactory.getLogger(DoctorServiceImpl.class);

    // private final UserRepository userRepository;

    private final AuthUtil authUtil;
    private final PhoneNumberGuard phoneNumberGuard;

    @Override
    public DoctorProfileResponse getMyProfile() {

        UserEntity user = authUtil.getLoggedInUser();

        DoctorProfileEntity doctor = doctorRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with that Id"));

        return mapToResponse(doctor);
    }

    @Override
    public DoctorProfileResponse updateMyProfile(UpdateDoctorProfileRequest request) {
        UserEntity user = authUtil.getLoggedInUser();

        log.info("===== PROFILE UPDATE DEBUG =====");
        log.info("Logged-in user ID: {}", user.getId());
        log.info("Existing email: {}", user.getEmail());
        log.info("Requested email: {}", request.getEmail());

        DoctorProfileEntity doctor = doctorRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with that Id"));

        if (request.getName() != null) {
            user.setName(request.getName());
        }

        if (request.getSpecialization() != null)
            doctor.setSpecialization(request.getSpecialization());

        if (request.getQualification() != null)
            doctor.setQualification(request.getQualification());

        if (request.getExperienceInYears() != null)
            doctor.setExperienceInYears(request.getExperienceInYears());

        if (request.getEmail() != null) {
            user.setEmail(request.getEmail());
        }

        phoneNumberGuard.changePhone(user, request.getPhoneNumber());

        if (request.getAvailabilityJson() != null)
            doctor.setAvailabilityJson(request.getAvailabilityJson());

        userRepository.save(user);
        DoctorProfileEntity saved = doctorRepository.save(doctor);

        return mapToResponse(saved);
    }

    private DoctorProfileResponse mapToResponse(DoctorProfileEntity doctor) {
        return DoctorProfileResponse.builder()
                .userId(doctor.getUser().getId())
                .name(doctor.getUser().getName())
                .email(doctor.getUser().getEmail())
                .phoneNumber(doctor.getUser().getPhoneNumber())
                .specialization(doctor.getSpecialization())
                .experienceInYears(doctor.getExperienceInYears())
                .qualification(doctor.getQualification())
                .availabilityJson(doctor.getAvailabilityJson())
                .build();
    }

    @Override
    @Transactional
    public List<DoctorProfileResponse> getAllDoctors() {

        return doctorRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }
}
