package com.vamshi.HospitalManagementSystem.pharmacy.services;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.vamshi.HospitalManagementSystem.appointment.entities.AppointmentEntity;
import com.vamshi.HospitalManagementSystem.common.enums.AppointmentStatus;
import com.vamshi.HospitalManagementSystem.common.enums.Role;
import com.vamshi.HospitalManagementSystem.common.utils.AccessGuard;
import com.vamshi.HospitalManagementSystem.common.utils.AuthUtil;
import com.vamshi.HospitalManagementSystem.exceptions.ResourceAlreadyExistsException;
import com.vamshi.HospitalManagementSystem.exceptions.ResourceNotFoundException;
import com.vamshi.HospitalManagementSystem.inventory.entities.MedicineEntity;
import com.vamshi.HospitalManagementSystem.inventory.repositories.InventoryRepository;
import com.vamshi.HospitalManagementSystem.inventory.services.InventoryService;
import com.vamshi.HospitalManagementSystem.notification.NotificationType;
import com.vamshi.HospitalManagementSystem.notification.services.NotificationPublisher;
import com.vamshi.HospitalManagementSystem.pharmacy.dtos.DispenseItemRequest;
import com.vamshi.HospitalManagementSystem.pharmacy.dtos.DispenseItemResponse;
import com.vamshi.HospitalManagementSystem.pharmacy.dtos.DispenseMedicineRequest;
import com.vamshi.HospitalManagementSystem.pharmacy.dtos.DispenseResponse;
import com.vamshi.HospitalManagementSystem.pharmacy.repositories.DispenseRepository;
import com.vamshi.HospitalManagementSystem.prescription.dtos.enums.DispensingStatus;
import com.vamshi.HospitalManagementSystem.prescription.entities.PrescriptionEntity;
import com.vamshi.HospitalManagementSystem.prescription.repositories.PrescriptionRepository;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;

@ExtendWith(MockitoExtension.class)
public class PharmacyServiceImplUnitTest {
        @Mock
        private PrescriptionRepository prescriptionRepository;
        @Mock
        private AuthUtil authUtil;
        @Mock
        private InventoryRepository inventoryRepository;
        @Mock
        private AccessGuard guard;
        @Mock
        private NotificationPublisher notificationPublisher;
        @Mock
        private DispenseRepository dispenseRepository;
        @Mock
        private InventoryService inventoryService;

        @InjectMocks
        private PharmacyServiceImpl pharmacyServiceImpl;

        @Test
        public void dispenceMedicine_with_correct_info() {
                // Arrange
                UserEntity pharmacist = UserEntity
                                .builder()
                                .id(UUID.randomUUID())
                                .staffId("P-0001")
                                .role(Role.PHARMACIST)
                                .isActive(true)
                                .build();

                UserEntity doctor = UserEntity
                                .builder()
                                .id(UUID.randomUUID())
                                .staffId("D-0001")
                                .role(Role.DOCTOR)
                                .isActive(true)
                                .build();

                UserEntity patient = UserEntity
                                .builder()
                                .id(UUID.randomUUID())
                                .phoneNumber("9087654321")
                                .role(Role.PATIENT)
                                .isActive(true)
                                .build();

                AppointmentEntity appointment = AppointmentEntity
                                .builder()
                                .doctor(doctor)
                                .patient(patient)
                                .status(AppointmentStatus.CONFIRMED)
                                .build();

                MedicineEntity medicine1 = MedicineEntity.builder()
                                .medicineName("M1")
                                .price(10.0)
                                .id(UUID.randomUUID())
                                .unit("mg")
                                .build();

                MedicineEntity medicine2 = MedicineEntity.builder()
                                .medicineName("M2")
                                .price(10.0)
                                .id(UUID.randomUUID())
                                .unit("mg")
                                .build();

                DispenseItemRequest p1 = DispenseItemRequest
                                .builder()
                                .medicineId(medicine1.getId()) // was UUID.randomUUID()
                                .quantityDispensed(2)
                                .build();

                DispenseItemRequest p2 = DispenseItemRequest
                                .builder()
                                .medicineId(medicine2.getId()) // was UUID.randomUUID()
                                .quantityDispensed(2)
                                .build();

                List<DispenseItemRequest> items = new ArrayList<>();
                items.add(p1);
                items.add(p2);

                PrescriptionEntity prescription = PrescriptionEntity
                                .builder()
                                .id(UUID.randomUUID())
                                .appointment(appointment)
                                .doctor(doctor)
                                .patient(patient)
                                .notes("test")
                                .build();

                DispenseMedicineRequest req = DispenseMedicineRequest.builder()
                                .items(items)
                                .build();

                when(authUtil.getLoggedInUser()).thenReturn(pharmacist);
                when(prescriptionRepository.findById(any())).thenReturn(Optional.of(prescription));
                when(inventoryRepository.findById(medicine1.getId())).thenReturn(Optional.of(medicine1));
                when(inventoryRepository.findById(medicine2.getId())).thenReturn(Optional.of(medicine2));
                when(dispenseRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
                // Act
                DispenseResponse res = pharmacyServiceImpl.dispenseMedicine(req);

                // 1. Response values
                assertEquals(40.0, res.getTotalAmount(), 0.001);
                assertEquals(prescription.getId(), res.getPrescriptionId());
                assertEquals(patient.getId(), res.getPatientId());
                assertEquals(pharmacist.getId(), res.getDispensedById());

                // 2. Items in the response
                assertEquals(2, res.getItems().size());

                DispenseItemResponse first = res.getItems().get(0);
                assertEquals(medicine1.getId(), first.getMedicineId());
                assertEquals(Integer.valueOf(2), first.getQuantityDispensed());
                assertEquals(10.0, first.getPricePerUnit(), 0.001);
                assertEquals(20.0, first.getTotalPrice(), 0.001);

                DispenseItemResponse second = res.getItems().get(1);
                assertEquals(medicine2.getId(), second.getMedicineId());

                // 3. Stock was reduced for each medicine
                verify(inventoryService).consumeMedicine(medicine1.getId(), 2);
                verify(inventoryService).consumeMedicine(medicine2.getId(), 2);

                // 4. Prescription marked as completed and saved
                assertEquals(DispensingStatus.COMPLETED, prescription.getDispensingStatus());
                verify(prescriptionRepository).save(prescription);

                // 5. Patient was notified once
                verify(notificationPublisher).notify(
                                eq(pharmacist),
                                eq(List.of(patient.getId())),
                                eq(NotificationType.PRESCRIPTION),
                                eq(prescription.getId()),
                                anyString(),
                                anyString());
        }

        @Test
        public void throw_error_when_alreadyDispenced() {
                // Arrange
                UserEntity doctor = UserEntity
                                .builder()
                                .id(UUID.randomUUID())
                                .staffId("D-0001")
                                .role(Role.DOCTOR)
                                .isActive(true)
                                .build();

                UserEntity patient = UserEntity
                                .builder()
                                .id(UUID.randomUUID())
                                .phoneNumber("9087654321")
                                .role(Role.PATIENT)
                                .isActive(true)
                                .build();

                AppointmentEntity appointment = AppointmentEntity
                                .builder()
                                .doctor(doctor)
                                .patient(patient)
                                .status(AppointmentStatus.CONFIRMED)
                                .build();

                PrescriptionEntity prescription = PrescriptionEntity
                                .builder()
                                .id(UUID.randomUUID())
                                .appointment(appointment)
                                .doctor(doctor)
                                .patient(patient)
                                .notes("test")
                                .build();

                DispenseItemRequest p1 = DispenseItemRequest
                                .builder()
                                .medicineId(UUID.randomUUID())
                                .quantityDispensed(2)
                                .build();

                DispenseItemRequest p2 = DispenseItemRequest
                                .builder()
                                .medicineId(UUID.randomUUID())
                                .quantityDispensed(2)
                                .build();

                List<DispenseItemRequest> items = new ArrayList<>();
                items.add(p1);
                items.add(p2);

                DispenseMedicineRequest req = DispenseMedicineRequest.builder()
                                .items(items)
                                .build();

                when(dispenseRepository.existsByPrescriptionId(prescription.getId()))
                                .thenReturn(true);

                when(prescriptionRepository.findById(any())).thenReturn(Optional.of(prescription));

                // Act and Assert
                ResourceAlreadyExistsException ex = assertThrows(ResourceAlreadyExistsException.class,
                                () -> pharmacyServiceImpl.dispenseMedicine(req));

                assertEquals("Prescription already dispensed", ex.getMessage());
                verify(inventoryRepository, never()).findById(any(UUID.class));
                verify(inventoryService, never()).consumeMedicine(any(), any());
                verify(dispenseRepository, never()).saveAll(any());
                verify(prescriptionRepository, never()).save(any());
                verify(notificationPublisher, never()).notify(any(), anyList(), any(), any(), anyString(), anyString());
        }

        @Test
        public void throw_exception_when_prescriptionNotFound() {
                // Arrange

                DispenseItemRequest p1 = DispenseItemRequest
                                .builder()
                                .medicineId(UUID.randomUUID())
                                .quantityDispensed(2)
                                .build();

                DispenseItemRequest p2 = DispenseItemRequest
                                .builder()
                                .medicineId(UUID.randomUUID())
                                .quantityDispensed(2)
                                .build();

                List<DispenseItemRequest> items = new ArrayList<>();
                items.add(p1);
                items.add(p2);

                DispenseMedicineRequest req = DispenseMedicineRequest.builder()
                                .items(items)
                                .build();

                when(prescriptionRepository.findById(any())).thenReturn(Optional.empty());

                // Act and assert
                ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                                () -> pharmacyServiceImpl.dispenseMedicine(req));

                assertEquals("Prescription not found", ex.getMessage());
                verify(inventoryRepository, never()).findById(any(UUID.class));
                verify(inventoryService, never()).consumeMedicine(any(), any());
                verify(dispenseRepository, never()).saveAll(any());
                verify(prescriptionRepository, never()).save(any());
                verify(notificationPublisher, never()).notify(any(), anyList(), any(), any(), anyString(), anyString());
                verify(dispenseRepository, never()).existsByPrescriptionId(any());
        }

        @Test
        public void throw_exception_when_medicine_not_found() {
                // Arrange
                UserEntity doctor = UserEntity
                                .builder()
                                .id(UUID.randomUUID())
                                .staffId("D-0001")
                                .role(Role.DOCTOR)
                                .isActive(true)
                                .build();

                UserEntity patient = UserEntity
                                .builder()
                                .id(UUID.randomUUID())
                                .phoneNumber("9087654321")
                                .role(Role.PATIENT)
                                .isActive(true)
                                .build();

                AppointmentEntity appointment = AppointmentEntity
                                .builder()
                                .doctor(doctor)
                                .patient(patient)
                                .status(AppointmentStatus.CONFIRMED)
                                .build();

                PrescriptionEntity prescription = PrescriptionEntity
                                .builder()
                                .id(UUID.randomUUID())
                                .appointment(appointment)
                                .doctor(doctor)
                                .patient(patient)
                                .notes("test")
                                .build();

                MedicineEntity medicine1 = MedicineEntity.builder()
                                .medicineName("M1")
                                .price(10.0)
                                .id(UUID.randomUUID())
                                .unit("mg")
                                .build();

                DispenseItemRequest p1 = DispenseItemRequest
                                .builder()
                                .medicineId(medicine1.getId())
                                .quantityDispensed(2)
                                .build();

                DispenseItemRequest p2 = DispenseItemRequest
                                .builder()
                                .medicineId(UUID.randomUUID())
                                .quantityDispensed(2)
                                .build();

                List<DispenseItemRequest> items = new ArrayList<>();
                items.add(p1);
                items.add(p2);

                DispenseMedicineRequest req = DispenseMedicineRequest.builder()
                                .items(items)
                                .build();

                when(prescriptionRepository.findById(req.getPrescriptionId())).thenReturn(Optional.of(prescription));
                when(dispenseRepository.existsByPrescriptionId(prescription.getId())).thenReturn(false);
                when(inventoryRepository.findById(p1.getMedicineId())).thenReturn(Optional.of(medicine1));
                when(inventoryRepository.findById(p2.getMedicineId())).thenReturn(Optional.empty());

                ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                                () -> pharmacyServiceImpl.dispenseMedicine(req));

                String expected = "Medicine not found: " + p2.getMedicineId();

                assertEquals(expected, ex.getMessage());
                verify(inventoryService, times(1)).consumeMedicine(medicine1.getId(), 2);
                verify(inventoryService, never()).consumeMedicine(eq(p2.getMedicineId()), any());
                verify(dispenseRepository, never()).saveAll(any());
                verify(prescriptionRepository, never()).save(any());
                verify(notificationPublisher, never()).notify(any(), anyList(), any(), any(), anyString(), anyString());
        }
}
