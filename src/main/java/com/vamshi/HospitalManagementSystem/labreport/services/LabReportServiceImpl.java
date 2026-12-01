package com.vamshi.HospitalManagementSystem.labreport.services;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.vamshi.HospitalManagementSystem.appointment.entities.AppointmentEntity;
import com.vamshi.HospitalManagementSystem.appointment.repositories.AppointmentRepository;
import com.vamshi.HospitalManagementSystem.common.enums.AppointmentStatus;
import com.vamshi.HospitalManagementSystem.common.utils.AuthUtil;
import com.vamshi.HospitalManagementSystem.exceptions.ResourceNotFoundException;
import com.vamshi.HospitalManagementSystem.labreport.dtos.CreateLabReportRequest;
import com.vamshi.HospitalManagementSystem.labreport.dtos.LabReportResponse;
import com.vamshi.HospitalManagementSystem.labreport.entities.LabReportEntity;
import com.vamshi.HospitalManagementSystem.labreport.repositories.LabReportRepository;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;
import com.vamshi.HospitalManagementSystem.common.utils.AccessGuard;
import org.springframework.security.access.AccessDeniedException;

import com.vamshi.HospitalManagementSystem.notification.NotificationType;
import com.vamshi.HospitalManagementSystem.notification.services.NotificationPublisher;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class LabReportServiceImpl implements LabReportService {

        private final LabReportRepository labReportRepository;
        private final AppointmentRepository appointmentRepository;
        private final S3Service s3Service;
        private final AccessGuard guard;
        private final AuthUtil authUtil;
        private final NotificationPublisher notificationPublisher;

        @Override
        public LabReportResponse createLabReport(CreateLabReportRequest request, MultipartFile file) {
                UserEntity radiologist = authUtil.getLoggedInUser();

                AppointmentEntity appointment = appointmentRepository.findById(request.getAppointmentId())
                                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));

                if (appointment.getStatus() != AppointmentStatus.CONFIRMED) {
                        throw new IllegalStateException(
                                        "Appointment must be CONFIRMED before uploading a lab report");
                }

                String fileKey = s3Service.uploadFile(file);

                LabReportEntity labReport = LabReportEntity.builder()
                                .appointment(appointment)
                                .patient(appointment.getPatient())
                                .radiologist(radiologist)
                                .reportType(request.getReportType())
                                .reportUrl(fileKey)
                                .findings(request.getFindings())
                                .build();

                LabReportEntity savedReport = labReportRepository.save(labReport);

                NotificationType type = NotificationType.forReport(savedReport.getReportType());
                String reportKind = type == NotificationType.RADIOLOGY_REPORT ? "radiology report" : "lab report";
                notificationPublisher.notify(radiologist, List.of(savedReport.getPatient().getId()),
                                type, savedReport.getId(),
                                "Report ready",
                                "Your " + reportKind + " is now available.");
                notificationPublisher.notify(radiologist, List.of(appointment.getDoctor().getId()),
                                type, savedReport.getId(),
                                "New report uploaded",
                                "A " + reportKind + " was uploaded for one of your patients.");

                return mapToResponse(savedReport);
        }

        @Override
        public LabReportResponse getLabReportById(UUID id) {
                LabReportEntity labReport = labReportRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException("Lab Report Not Found"));
                UserEntity me = guard.me();

                switch (me.getRole()) {
                        case PATIENT -> {
                                if (!labReport.getPatient().getId().equals(me.getId()))
                                        deny();
                        }
                        case DOCTOR -> guard.requireDoctorHasPatient(labReport.getPatient().getId());
                        case RADIOLOGIST -> {
                                if (!labReport.getRadiologist().getId().equals(me.getId()))
                                        deny();
                        }
                        case ADMIN -> {
                        }
                        default -> deny();
                }
                return mapToResponse(labReport);
        }

        @Override
        public List<LabReportResponse> getLabReportByPatientId(UUID patientId) {
                guard.requireSelfIfPatient(patientId);
                guard.requireDoctorHasPatient(patientId);
                List<LabReportEntity> labReports = labReportRepository.findByPatientId(patientId);

                return labReports
                                .stream()
                                .map(this::mapToResponse)
                                .toList();
        }

        @Override
        public List<LabReportResponse> getLabReportByAppointmentId(UUID appointmentId) {
                AppointmentEntity appointment = appointmentRepository.findById(appointmentId)
                                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));

                UserEntity me = guard.me();

                switch (me.getRole()) {
                        case PATIENT -> {
                                if (!appointment.getPatient().getId().equals(me.getId()))
                                        deny();
                        }
                        case DOCTOR -> {
                                if (!appointment.getDoctor().getId().equals(me.getId()))
                                        deny();
                        }
                        case RADIOLOGIST, ADMIN -> {
                        }
                        default -> deny();
                }

                List<LabReportEntity> labReports = labReportRepository.findByAppointmentId(appointmentId);

                return labReports
                                .stream()
                                .map(this::mapToResponse)
                                .toList();
        }

        @Override
        @Transactional
        public List<LabReportResponse> getMyLabReports() {
                UserEntity radiologist = authUtil.getLoggedInUser();
                return labReportRepository
                                .findByRadiologistId(radiologist.getId())
                                .stream()
                                .map(this::mapToResponse)
                                .toList();
        }

        private LabReportResponse mapToResponse(LabReportEntity labReport) {
                return LabReportResponse.builder()
                                .reportId(labReport.getId())
                                .appointmentId(labReport.getAppointment().getId())
                                .patientId(labReport.getPatient().getId())
                                .patientName(labReport.getPatient().getName())
                                .radiologistId(labReport.getRadiologist().getId())
                                .radiologistName(labReport.getRadiologist().getName())
                                .reportType(labReport.getReportType().name())
                                .reportUrl(labReport.getReportUrl())
                                .findings(labReport.getFindings())
                                .createdAt(labReport.getCreatedAt())
                                .build();
        }

        @Override
        public String getDownloadUrl(UUID reportId) {
                LabReportEntity report = labReportRepository
                                .findById(reportId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Lab report not found"));

                UserEntity me = guard.me();

                switch (me.getRole()) {
                        case PATIENT -> {
                                if (!report.getPatient().getId().equals(me.getId()))
                                        deny();
                        }
                        case DOCTOR -> guard.requireDoctorHasPatient(report.getPatient().getId());
                        case RADIOLOGIST -> {
                                if (!report.getRadiologist().getId().equals(me.getId()))
                                        deny();
                        }
                        case ADMIN -> {
                        }
                        default -> deny();
                }

                return s3Service.generateDownloadUrl(report.getReportUrl());
        }

        private void deny() {
                throw new AccessDeniedException("Not allowed");
        }
}
