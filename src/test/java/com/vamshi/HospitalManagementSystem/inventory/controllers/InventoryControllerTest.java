package com.vamshi.HospitalManagementSystem.inventory.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.context.annotation.FilterType;
import com.vamshi.HospitalManagementSystem.auth.security.JwtFilter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vamshi.HospitalManagementSystem.inventory.dtos.MedicineResponse;
import com.vamshi.HospitalManagementSystem.inventory.dtos.UpdateMedicineRequest;
import com.vamshi.HospitalManagementSystem.inventory.services.InventoryService;

@WebMvcTest(controllers = InventoryController.class, excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtFilter.class))
public class InventoryControllerTest {
    @Autowired
    MockMvc mockMvc;
    @Autowired
    ObjectMapper objectMapper;
    @MockitoBean
    InventoryService inventoryService;

    @Test
    @WithMockUser
    void updateMedicine_returns200_whenRequestIsValid() throws Exception {
        UUID id = UUID.randomUUID();
        UpdateMedicineRequest req = new UpdateMedicineRequest();
        req.setPrice(10.0);
        req.setExpiryDate(LocalDate.now().plusMonths(6));
        req.setQuantity(5);
        req.setUnit("mg");

        MedicineResponse res = MedicineResponse.builder()
                .id(id)
                .medicineName("Paracetamol")
                .quantity(5)
                .unit("mg")
                .expiryDate(req.getExpiryDate())
                .price(10.0)
                .build();

        when(inventoryService.updateMedicine(eq(id), any(UpdateMedicineRequest.class)))
                .thenReturn(res);

        mockMvc.perform(put("/api/inventory/{id}", id)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Medicine updated successfully"))
                .andExpect(jsonPath("$.data.medicineName").value("Paracetamol"));

    }
}
