package com.vamshi.HospitalManagementSystem.common.utils;

import java.util.Arrays;
import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import com.vamshi.HospitalManagementSystem.appointment.repositories.AppointmentRepository;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;
import com.vamshi.HospitalManagementSystem.common.enums.Role;

@Component
@RequiredArgsConstructor
public class AccessGuard {

    private final AuthUtil authUtil;
    private final AppointmentRepository appointmentRepository;

    public UserEntity me() {
        return authUtil.getLoggedInUser();
    }

    /**
     * Patient may only touch their own id. Staff pass through (checked separately).
     */
    public void requireSelfIfPatient(UUID patientId) {
        UserEntity me = me();
        if (me.getRole() == Role.PATIENT && !me.getId().equals(patientId)) {
            throw new AccessDeniedException("You can only access your own records");
        }
    }

    /**
     * Doctor may only touch their own id. Other roles pass through (checked separately).
     */
    public void requireSelfIfDoctor(UUID doctorId) {
        UserEntity me = me();
        if (me.getRole() == Role.DOCTOR && !me.getId().equals(doctorId)) {
            throw new AccessDeniedException("You can only access your own records");
        }
    }

    /** Doctor may only see a patient they have an appointment with. */
    public void requireDoctorHasPatient(UUID patientId) {
        UserEntity me = me();
        if (me.getRole() == Role.DOCTOR
                && !appointmentRepository.existsByPatientIdAndDoctorId(patientId, me.getId())) {
            throw new AccessDeniedException("This patient is not assigned to you");
        }
    }

    public void requireRole(Role... allowed) {
        Role mine = me().getRole();
        if (!Arrays.asList(allowed).contains(mine)) {
            throw new AccessDeniedException("Not allowed");
        }
    }
}