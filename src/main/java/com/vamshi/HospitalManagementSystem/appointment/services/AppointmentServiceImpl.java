package com.vamshi.HospitalManagementSystem.appointment.services;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.vamshi.HospitalManagementSystem.appointment.dtos.AppointmentResponse;
import com.vamshi.HospitalManagementSystem.appointment.dtos.CreateAppointmentRequest;
import com.vamshi.HospitalManagementSystem.appointment.dtos.UpdateAppointmentStatusRequest;
import com.vamshi.HospitalManagementSystem.appointment.entities.AppointmentEntity;
import com.vamshi.HospitalManagementSystem.appointment.repositories.AppointmentRepository;
import com.vamshi.HospitalManagementSystem.common.PageResponse;
import com.vamshi.HospitalManagementSystem.common.enums.AppointmentStatus;
import com.vamshi.HospitalManagementSystem.common.enums.Role;
import com.vamshi.HospitalManagementSystem.common.utils.AuthUtil;
import com.vamshi.HospitalManagementSystem.doctor.entities.DoctorProfileEntity;
import com.vamshi.HospitalManagementSystem.doctor.repositories.DoctorProfileRepository;
import com.vamshi.HospitalManagementSystem.exceptions.ResourceNotFoundException;
import com.vamshi.HospitalManagementSystem.exceptions.UnauthorizedRoleException;
import com.vamshi.HospitalManagementSystem.notification.NotificationText;
import com.vamshi.HospitalManagementSystem.notification.NotificationType;
import com.vamshi.HospitalManagementSystem.notification.services.NotificationPublisher;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;
import com.vamshi.HospitalManagementSystem.user.repositories.UserRepository;
import com.vamshi.HospitalManagementSystem.common.utils.AccessGuard;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AppointmentServiceImpl implements AppointmentService {

        private final UserRepository userRepository;

        private final AppointmentRepository appointmentRepository;

        private final DoctorProfileRepository doctorProfileRepository;

        private final AuthUtil authUtil;

        private final AccessGuard guard;

        private final NotificationPublisher notificationPublisher;

        private static final int DEFAULT_PAGE_SIZE = 20;
        private static final int MAX_PAGE_SIZE = 50;

        @Override
        public AppointmentResponse createAppointment(CreateAppointmentRequest request) {

                UserEntity createdBy = authUtil.getLoggedInUser();
                Optional<UserEntity> patientOptional = userRepository.findById(request.getPatientId());
                if (patientOptional.isEmpty()) {
                        throw new ResourceNotFoundException("Patient Not Found With That ID");
                }

                UserEntity patient = patientOptional.get();
                if (patient.getRole() != Role.PATIENT) {
                        throw new UnauthorizedRoleException("Role Mismatch");
                }

                Optional<UserEntity> doctorOptional = userRepository.findById(request.getDoctorId());
                if (doctorOptional.isEmpty()) {
                        throw new ResourceNotFoundException("Doctor Not Found With That ID");
                }

                UserEntity doctor = doctorOptional.get();
                if (doctor.getRole() != Role.DOCTOR) {
                        throw new UnauthorizedRoleException("Role Mismatch");
                }

                if (createdBy.getRole() == Role.PATIENT &&
                                !createdBy.getId().equals(request.getPatientId())) {
                        throw new UnauthorizedRoleException("Patients can only book appointments for themselves");
                }

                AppointmentEntity appointment = AppointmentEntity.builder()
                                .patient(patient)
                                .doctor(doctor)
                                .scheduledAt(request.getScheduledAt())
                                .notes(request.getNotes())
                                .createdBy(createdBy)
                                .status(AppointmentStatus.PENDING)
                                .build();

                AppointmentEntity saved = appointmentRepository.save(appointment);

                String when = NotificationText.onWhen(saved.getScheduledAt());
                notificationPublisher.notify(createdBy, List.of(doctor.getId()),
                                NotificationType.APPOINTMENT, saved.getId(),
                                "New appointment request",
                                "You have a new appointment request" + when + ".");
                // Only reaches the patient when someone else (e.g. a receptionist) booked it.
                notificationPublisher.notify(createdBy, List.of(patient.getId()),
                                NotificationType.APPOINTMENT, saved.getId(),
                                "Appointment booked",
                                "Your appointment with Dr. " + doctor.getName() + when + " has been booked.");

                return mapToResponse(saved);

        }

        @Override
        public PageResponse<AppointmentResponse> getAllAppointments(int page, int size) {
                if (page < 0)
                        page = 0;
                if (size < 1)
                        size = DEFAULT_PAGE_SIZE;

                if (size > MAX_PAGE_SIZE) {
                        size = MAX_PAGE_SIZE;
                }

                Pageable pageable = PageRequest.of(page, size, Sort.by("scheduledAt").descending());

                Page<AppointmentEntity> appointmentPage = appointmentRepository
                                .findAll(pageable);

                return PageResponse.from(appointmentPage.map(this::mapToResponse));
        }

        @Override
        public List<AppointmentResponse> getAppointmentsByPatient(UUID patientId) {

                guard.requireSelfIfPatient(patientId);
                guard.requireDoctorHasPatient(patientId);

                return appointmentRepository.findByPatientId(patientId)
                                .stream()
                                .map(this::mapToResponse)
                                .toList();
        }

        @Override
        public List<AppointmentResponse> getAppointmentsByDoctor(UUID doctorId) {

                guard.requireSelfIfDoctor(doctorId);

                return appointmentRepository.findByDoctorId(doctorId).stream()
                                .map(this::mapToResponse)
                                .toList();
        }

        @Override
        public AppointmentResponse updateAppointmentStatus(UUID appointmentId, UpdateAppointmentStatusRequest request) {

                AppointmentEntity appointment = appointmentRepository.findById(appointmentId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Appointment not found"));

                UserEntity me = guard.me();

                if (me.getRole() == Role.DOCTOR
                                && !appointment.getDoctor().getId().equals(me.getId())) {
                        deny();
                }

                appointment.setStatus(
                                request.getStatus());

                AppointmentEntity saved = appointmentRepository
                                .save(
                                                appointment);

                notifyStatusChange(me, saved);

                return mapToResponse(
                                saved);
        }

        private void notifyStatusChange(UserEntity actor, AppointmentEntity appointment) {
                String when = NotificationText.onWhen(appointment.getScheduledAt());
                String withDoctor = " with Dr. " + appointment.getDoctor().getName();

                String title;
                String body;
                switch (appointment.getStatus()) {
                        case CONFIRMED -> {
                                title = "Appointment confirmed";
                                body = "Your appointment" + withDoctor + when + " is confirmed.";
                        }
                        case CANCELLED -> {
                                title = "Appointment cancelled";
                                body = "Your appointment" + withDoctor + when + " has been cancelled.";
                        }
                        case COMPLETED -> {
                                title = "Appointment completed";
                                body = "Your appointment" + withDoctor + when + " is marked as completed.";
                        }
                        case NO_SHOW -> {
                                title = "Appointment missed";
                                body = "Your appointment" + withDoctor + when + " was marked as missed.";
                        }
                        default -> {
                                title = "Appointment updated";
                                body = "Your appointment" + withDoctor + when + " has been updated.";
                        }
                }

                notificationPublisher.notify(actor, List.of(appointment.getPatient().getId()),
                                NotificationType.APPOINTMENT, appointment.getId(), title, body);

                // Doctor hears about changes made by someone else (e.g. the receptionist).
                notificationPublisher.notify(actor, List.of(appointment.getDoctor().getId()),
                                NotificationType.APPOINTMENT, appointment.getId(),
                                title,
                                "An appointment" + when + " is now "
                                                + appointment.getStatus().name().toLowerCase().replace('_', ' ') + ".");
        }

        @Override
        public AppointmentResponse getAppointmentById(UUID id) {

                AppointmentEntity appointment = appointmentRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));

                UserEntity me = guard.me();

                switch (me.getRole()) {
                        case PATIENT -> {
                                if (!appointment.getPatient().getId().equals(me.getId())) {
                                        deny();
                                }
                        }
                        case DOCTOR -> {
                                if (!appointment.getDoctor().getId().equals(me.getId())) {
                                        deny();
                                }
                        }
                        case RECEPTIONIST, ADMIN, RADIOLOGIST -> {
                                // Allowed
                        }
                        default -> deny();
                }

                return mapToResponse(appointment);
        }

        private AppointmentResponse mapToResponse(
                        AppointmentEntity appointment) {
                DoctorProfileEntity doctorProfile = doctorProfileRepository
                                .findByUserId(appointment.getDoctor().getId())
                                .orElse(null);

                return AppointmentResponse.builder()
                                .appointmentId(
                                                appointment.getId())
                                .patientId(
                                                appointment.getPatient().getId())
                                .patientName(
                                                appointment.getPatient().getName())
                                .doctorId(
                                                appointment.getDoctor().getId())
                                .doctorName(
                                                appointment.getDoctor().getName())
                                .createdById(appointment.getCreatedBy().getId())
                                .doctorSpecialization(
                                                doctorProfile != null
                                                                ? doctorProfile.getSpecialization()
                                                                : null)
                                .createdByName(appointment.getCreatedBy().getName())
                                .scheduledAt(
                                                appointment.getScheduledAt())

                                .status(
                                                appointment.getStatus())
                                .notes(
                                                appointment.getNotes())
                                .createdAt(
                                                appointment.getCreatedAt())
                                .build();
        }

        private void deny() {
                throw new AccessDeniedException("Not allowed");
        }

}
