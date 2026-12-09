package com.vamshi.HospitalManagementSystem.prescription.services;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vamshi.HospitalManagementSystem.appointment.entities.AppointmentEntity;
import com.vamshi.HospitalManagementSystem.appointment.repositories.AppointmentRepository;
import com.vamshi.HospitalManagementSystem.common.enums.AppointmentStatus;
import com.vamshi.HospitalManagementSystem.common.utils.AuthUtil;
import com.vamshi.HospitalManagementSystem.doctor.entities.DoctorProfileEntity;
import com.vamshi.HospitalManagementSystem.doctor.repositories.DoctorProfileRepository;
import com.vamshi.HospitalManagementSystem.exceptions.ResourceAlreadyExistsException;
import com.vamshi.HospitalManagementSystem.exceptions.ResourceNotFoundException;
import com.vamshi.HospitalManagementSystem.prescription.dtos.CreatePrescriptionRequest;
import com.vamshi.HospitalManagementSystem.prescription.dtos.PrescriptionItemResponse;
import com.vamshi.HospitalManagementSystem.prescription.dtos.PrescriptionResponse;
import com.vamshi.HospitalManagementSystem.prescription.dtos.UpdatePrescriptionRequest;
import com.vamshi.HospitalManagementSystem.prescription.entities.PrescriptionEntity;
import com.vamshi.HospitalManagementSystem.prescription.entities.PrescriptionItemEntity;
import com.vamshi.HospitalManagementSystem.prescription.repositories.PrescriptionRepository;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;
import com.vamshi.HospitalManagementSystem.inventory.repositories.InventoryRepository;
import com.vamshi.HospitalManagementSystem.inventory.entities.MedicineEntity;
import com.vamshi.HospitalManagementSystem.common.utils.AccessGuard;
import org.springframework.security.access.AccessDeniedException;
import com.vamshi.HospitalManagementSystem.common.enums.Role;
import com.vamshi.HospitalManagementSystem.prescription.dtos.enums.DispensingStatus;

import com.vamshi.HospitalManagementSystem.notification.NotificationType;
import com.vamshi.HospitalManagementSystem.notification.services.NotificationPublisher;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PrescriptionServiceImpl implements PrescriptionService {

        private final PrescriptionRepository prescriptionRepository;

        private final AppointmentRepository appointmentRepository;

        private final DoctorProfileRepository doctorProfileRepository;

        private final InventoryRepository inventoryRepository;

        private final PdfGeneratorService pdfGeneratorService;

        private final AccessGuard guard;

        private final AuthUtil authUtil;

        private final NotificationPublisher notificationPublisher;

        @Override
        public PrescriptionResponse createPrescription(CreatePrescriptionRequest request) {
                UserEntity doctor = authUtil.getLoggedInUser();

                AppointmentEntity appointment = appointmentRepository.findById(request.getAppointmentId())
                                .orElseThrow(() -> new ResourceNotFoundException("No Appointment Found"));

                guard.requireSelfIfDoctor(appointment.getDoctor().getId());

                if (appointment.getStatus() != AppointmentStatus.CONFIRMED) {
                        throw new IllegalStateException("Appointment must be CONFIRMED before writing prescription");
                }

                if (prescriptionRepository.existsByAppointmentId(appointment.getId())) {
                        throw new ResourceAlreadyExistsException("Prescription Already Created");
                }

                PrescriptionEntity prescription = PrescriptionEntity.builder()
                                .doctor(doctor)
                                .patient(appointment.getPatient())
                                .appointment(appointment)
                                .notes(request.getNotes())
                                .build();

                List<PrescriptionItemEntity> items = request.getItems()
                                .stream()
                                .map(itemRequest -> {

                                        int quantity = itemRequest.getDurationDays()
                                                        * itemRequest.getFrequency().getDosesPerDay();

                                        MedicineEntity medicine = inventoryRepository
                                                        .findById(itemRequest.getMedicineId())
                                                        .orElseThrow(() -> new ResourceNotFoundException(
                                                                        "Medicine not found: "
                                                                                        + itemRequest.getMedicineId()));

                                        return PrescriptionItemEntity.builder()
                                                        .medicine(medicine)
                                                        .dosage(itemRequest.getDosage())
                                                        .duration(itemRequest.getDurationDays())
                                                        .instructions(itemRequest.getInstructions())
                                                        .frequency(itemRequest.getFrequency())
                                                        .quantity(quantity)
                                                        .prescription(prescription)
                                                        .build();
                                })
                                .toList();

                prescription.setItems(items);

                PrescriptionEntity savedPrescription = prescriptionRepository.save(prescription);

                notificationPublisher.notify(doctor, List.of(savedPrescription.getPatient().getId()),
                                NotificationType.PRESCRIPTION, savedPrescription.getId(),
                                "New prescription",
                                "Dr. " + doctor.getName() + " has issued you a new prescription.");
                notificationPublisher.notify(doctor,
                                notificationPublisher.activeUserIdsWithRole(Role.PHARMACIST),
                                NotificationType.PRESCRIPTION, savedPrescription.getId(),
                                "New prescription to dispense",
                                "A new prescription is waiting to be dispensed.");

                return mapToResponse(savedPrescription);
        }

        @Override
        public PrescriptionResponse getPrescriptionByPrescriptionId(UUID id) {
                PrescriptionEntity prescription = loadAuthorized(id);

                return mapToResponse(prescription);
        }

        @Override
        public List<PrescriptionResponse> getPrescriptionsByDoctor(UUID doctorId) {

                UserEntity me = guard.me();

                if (me.getRole() == Role.DOCTOR && !doctorId.equals(me.getId())) {
                        deny();
                }

                List<PrescriptionEntity> prescriptions = prescriptionRepository.findByDoctorId(doctorId);

                return prescriptions.stream()
                                .map(this::mapToResponse)
                                .toList();
        }

        @Override
        public List<PrescriptionResponse> getPrescriptionsByPatient(UUID patientId) {
                guard.requireSelfIfPatient(patientId);
                guard.requireDoctorHasPatient(patientId);
                List<PrescriptionEntity> prescriptions = prescriptionRepository.findByPatientId(patientId);

                return prescriptions.stream()
                                .map(this::mapToResponse)
                                .toList();
        }

        private PrescriptionResponse mapToResponse(PrescriptionEntity prescription) {
                List<PrescriptionItemResponse> items = prescription.getItems()
                                .stream()
                                .map(this::mapItemToResponse)
                                .toList();
                DoctorProfileEntity doctorProfile = doctorProfileRepository
                                .findByUserId(prescription.getDoctor().getId())
                                .orElse(null);

                return PrescriptionResponse.builder()
                                .prescriptionId(prescription.getId())
                                .appointmentId(prescription.getAppointment().getId())
                                .doctorId(prescription.getDoctor().getId())
                                .doctorName(prescription.getDoctor().getName())
                                .patientId(prescription.getPatient().getId())
                                .patientName(prescription.getPatient().getName())
                                .dispensingStatus(
                                                prescription.getDispensingStatus().name())
                                .doctorSpecialization(
                                                doctorProfile != null
                                                                ? doctorProfile.getSpecialization()
                                                                : null)
                                .items(items)
                                .notes(prescription.getNotes())
                                .createdAt(prescription.getCreatedAt())
                                .build();
        }

        private PrescriptionItemResponse mapItemToResponse(
                        PrescriptionItemEntity item) {

                return PrescriptionItemResponse.builder()
                                .itemId(item.getId())
                                .medicineId(
                                                item.getMedicine() != null
                                                                ? item.getMedicine().getId()
                                                                : null)
                                .medicineName(
                                                item.getMedicine() != null
                                                                ? item.getMedicine().getMedicineName()
                                                                : null)
                                .dosage(item.getDosage())
                                .pricePerUnit(item.getMedicine() != null ? item.getMedicine().getPrice() : null)
                                .instructions(item.getInstructions())
                                .durationInDays(item.getDuration())
                                .frequency(item.getFrequency())
                                .quantity(item.getQuantity())
                                .build();
        }

        @Override
        @Transactional
        public PrescriptionEntity getPrescriptionEntityById(UUID id) {

                // System.out.println("=== METHOD STARTED ===");

                PrescriptionEntity prescription = prescriptionRepository
                                .findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Prescription not found"));

                // System.out.println("=== PRESCRIPTION FOUND ===");

                // int size = prescription.getItems().size();

                // System.out.println("=== ITEMS SIZE: " + size + " ===");

                return prescription;
        }

        @Override
        @Transactional
        public PrescriptionResponse updatePrescription(
                        UUID prescriptionId,
                        UpdatePrescriptionRequest request) {

                PrescriptionEntity prescription = loadAuthorized(prescriptionId);

                if (guard.me().getRole() != Role.DOCTOR) {
                        deny();
                }

                if (prescription.getDispensingStatus() == DispensingStatus.COMPLETED) {
                        throw new IllegalStateException(
                                        "Prescription already dispensed and cannot be edited");
                }

                if (request.getNotes() != null) {
                        prescription.setNotes(request.getNotes());
                }

                if (request.getItems() != null
                                && !request.getItems().isEmpty()) {

                        prescription.getItems().clear();

                        List<PrescriptionItemEntity> newItems = request
                                        .getItems()
                                        .stream()
                                        .map(item -> {

                                                int quantity = item.getDurationDays()
                                                                * item.getFrequency().getDosesPerDay();

                                                MedicineEntity medicine = inventoryRepository
                                                                .findById(item.getMedicineId())
                                                                .orElseThrow(() -> new ResourceNotFoundException(
                                                                                "Medicine not found: " + item
                                                                                                .getMedicineId()));

                                                return PrescriptionItemEntity.builder()
                                                                .medicine(medicine)
                                                                .dosage(item.getDosage())
                                                                .duration(item.getDurationDays())
                                                                .instructions(item.getInstructions())
                                                                .frequency(item.getFrequency())
                                                                .quantity(quantity)
                                                                .prescription(prescription)
                                                                .build();
                                        })
                                        .toList();

                        prescription.getItems().addAll(newItems);
                }

                PrescriptionEntity saved = prescriptionRepository
                                .save(prescription);

                notificationPublisher.notify(guard.me(), List.of(saved.getPatient().getId()),
                                NotificationType.PRESCRIPTION, saved.getId(),
                                "Prescription updated",
                                "Dr. " + saved.getDoctor().getName() + " has updated your prescription.");

                return mapToResponse(saved);
        }

        @Override
        @Transactional(readOnly = true)
        public PrescriptionResponse getPrescriptionByAppointmentId(UUID appointmentId) {

                PrescriptionEntity prescription = prescriptionRepository.findByAppointmentId(appointmentId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Prescription not found for appointment: "
                                                                + appointmentId));

                authorize(prescription);

                return mapToResponse(prescription);
        }

        @Override
        @Transactional(readOnly = true)
        public byte[] downloadPrescriptionPdf(UUID id) {

                PrescriptionEntity prescription = loadAuthorized(id);
                return pdfGeneratorService.generatePrescriptionPdf(prescription);
        }

        @Override
        @Transactional(readOnly = true)
        public List<PrescriptionResponse> getAllPrescriptions(UUID patientId) {
                List<PrescriptionEntity> prescriptions = prescriptionRepository.findAll();

                return prescriptions.stream()
                                .map(this::mapToResponse)
                                .toList();
        }

        private PrescriptionEntity loadAuthorized(UUID id) {
                PrescriptionEntity p = prescriptionRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException("Prescription not found"));
                authorize(p);
                return p;
        }

        /** Patient sees own, doctor sees the ones they wrote, pharmacist/admin see all. */
        private void authorize(PrescriptionEntity p) {
                UserEntity me = guard.me();
                switch (me.getRole()) {
                        case PATIENT -> {
                                if (!p.getPatient().getId().equals(me.getId()))
                                        deny();
                        }
                        case DOCTOR -> {
                                if (!p.getDoctor().getId().equals(me.getId()))
                                        deny();
                        }
                        case PHARMACIST, ADMIN -> {
                        }
                        default -> deny();
                }
        }

        private void deny() {
                throw new AccessDeniedException("Not allowed");
        }

}
