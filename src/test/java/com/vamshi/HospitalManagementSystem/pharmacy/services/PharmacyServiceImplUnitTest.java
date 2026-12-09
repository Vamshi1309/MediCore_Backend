package com.vamshi.HospitalManagementSystem.pharmacy.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.vamshi.HospitalManagementSystem.pharmacy.dtos.DispenseResponse;
import com.vamshi.HospitalManagementSystem.pharmacy.entities.DispenseEntity;
import com.vamshi.HospitalManagementSystem.common.enums.Role;
import com.vamshi.HospitalManagementSystem.common.utils.AccessGuard;
import com.vamshi.HospitalManagementSystem.inventory.entities.MedicineEntity;
import com.vamshi.HospitalManagementSystem.pharmacy.repositories.DispenseRepository;
import com.vamshi.HospitalManagementSystem.prescription.entities.PrescriptionEntity;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;
import com.vamshi.HospitalManagementSystem.user.repositories.UserRepository;

@ExtendWith(MockitoExtension.class)
public class PharmacyServiceImplUnitTest {

    @Mock
    AccessGuard guard;
    @Mock
    DispenseRepository dispenseRepository;
    @Mock
    UserRepository userRepository;

    @InjectMocks
    PharmacyServiceImpl pharmacyService;

    @Test
    public void getDispenceHistory_withPatientId() {
        // Arrange

        UUID id = UUID.randomUUID();
        UUID pid = UUID.randomUUID();

        UserEntity patient = UserEntity
                .builder()
                .id(id)
                .name("Vamshi")
                .role(Role.PATIENT)
                .password("test123")
                .phoneNumber("9999999991")
                .build();

        UserEntity pharmacist = UserEntity
                .builder()
                .id(pid)
                .name("Aravindh")
                .role(Role.PHARMACIST)
                .password("test123")
                .staffId("PH-001")
                .build();

        PrescriptionEntity prescription = PrescriptionEntity.builder()
                .id(UUID.randomUUID())
                .build();

        MedicineEntity medicine1 = MedicineEntity
                .builder()
                .id(UUID.randomUUID())
                .addedBy(pharmacist)
                .createdAt(LocalDateTime.now())
                .expiryDate(LocalDate.now().plusYears(1))
                .medicineName("Test Medicine 1")
                .build();

        MedicineEntity medicine2 = MedicineEntity
                .builder()
                .id(UUID.randomUUID())
                .addedBy(pharmacist)
                .createdAt(LocalDateTime.now())
                .expiryDate(LocalDate.now().plusYears(1))
                .medicineName("Test Medicine 2")
                .build();

        DispenseEntity dispenseEntity1 = DispenseEntity
                .builder()
                .medicine(medicine1)
                .dispensedBy(pharmacist)
                .prescription(prescription)
                .dispensedAt(LocalDateTime.now())
                .patient(patient)
                .notes("Test Notes")
                .build();

        DispenseEntity dispenseEntity2 = DispenseEntity
                .builder()
                .medicine(medicine2)
                .prescription(prescription)
                .dispensedBy(pharmacist)
                .dispensedAt(LocalDateTime.now())
                .patient(patient)
                .notes("Test Notes")
                .build();

        List<DispenseEntity> response = new ArrayList<>();
        response.add(dispenseEntity2);
        response.add(dispenseEntity1);

        when(dispenseRepository.findByPatientIdOrderByDispensedAtDesc(id)).thenReturn(response);

        // Action
        List<DispenseResponse> history = pharmacyService.getDispenseHistoryByPatient(id);

        // Assert
        assertEquals(2, history.size());
        assertEquals("Test Medicine 2", history.get(0).getItems().get(0).getMedicineName());
        assertEquals("Test Medicine 1", history.get(1).getItems().get(0).getMedicineName());
        assertEquals(response.get(0).getPatient().getName(), history.get(0).getPatientName());
        assertEquals(response.get(0).getDispensedBy().getName(), history.get(0).getDispensedByName());
        verify(guard).requireSelfIfPatient(id);
    }
}
