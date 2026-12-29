package com.vamshi.HospitalManagementSystem.inventory.services;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.vamshi.HospitalManagementSystem.common.enums.Role;
import com.vamshi.HospitalManagementSystem.common.utils.AuthUtil;
import com.vamshi.HospitalManagementSystem.exceptions.ResourceAlreadyExistsException;
import com.vamshi.HospitalManagementSystem.inventory.dtos.AddMedicineRequest;
import com.vamshi.HospitalManagementSystem.inventory.dtos.MedicineResponse;
import com.vamshi.HospitalManagementSystem.inventory.entities.MedicineEntity;
import com.vamshi.HospitalManagementSystem.inventory.repositories.InventoryRepository;
import com.vamshi.HospitalManagementSystem.notification.services.NotificationPublisher;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;

@ExtendWith(MockitoExtension.class)
public class InventoryServiceImplTest {
    @Mock
    private InventoryRepository inventoryRepository;
    @Mock
    private AuthUtil authUtil;
    @Mock
    private NotificationPublisher notificationPublisher;

    @InjectMocks
    private InventoryServiceImpl inventoryServiceImpl;

    @Test
    public void addMedicine_with_correct_info() {
        // Arrange
        UserEntity pharmacist = UserEntity
                .builder()
                .id(UUID.randomUUID())
                .name("Pharmacist")
                .staffId("P-0001")
                .role(Role.PHARMACIST)
                .isActive(true)
                .build();

        AddMedicineRequest req = new AddMedicineRequest();

        req.setMedicineName("M1");
        req.setQuantity(50);

        req.setUnit("mg");
        req.setExpiryDate(LocalDate.now().plusYears(1));
        
        req.setPrice(10.0);

        when(inventoryRepository.existsByMedicineName("M1")).thenReturn(false);
        when(authUtil.getLoggedInUser()).thenReturn(pharmacist);
        when(inventoryRepository.save(any(MedicineEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        MedicineResponse res = inventoryServiceImpl.addMedicine(req);

        // Assert
        assertEquals("M1", res.getMedicineName());
        assertEquals(Integer.valueOf(50), res.getQuantity());
        assertEquals("mg", res.getUnit());
        assertEquals(req.getExpiryDate(), res.getExpiryDate());
        assertEquals(10.0, res.getPrice(), 0.001);
        assertEquals(pharmacist.getId(), res.getAddedById());
        assertEquals("Pharmacist", res.getAddedByName());
        verify(inventoryRepository).save(any(MedicineEntity.class));
    }

    @Test
    public void throw_exception_when_medicine_already_exists() {
        // Arrange
        AddMedicineRequest req = new AddMedicineRequest();
        req.setMedicineName("M1");
        req.setQuantity(50);
        req.setUnit("mg");
        req.setExpiryDate(LocalDate.now().plusYears(1));
        req.setPrice(10.0);

        when(inventoryRepository.existsByMedicineName("M1")).thenReturn(true);

        // Act and Assert
        ResourceAlreadyExistsException ex = assertThrows(ResourceAlreadyExistsException.class,
                () -> inventoryServiceImpl.addMedicine(req));

        assertEquals("Medicine already exists: M1", ex.getMessage());
        verify(authUtil, never()).getLoggedInUser();
        verify(inventoryRepository, never()).save(any());
    }
}
