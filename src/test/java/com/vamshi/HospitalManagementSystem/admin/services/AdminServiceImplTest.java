package com.vamshi.HospitalManagementSystem.admin.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.vamshi.HospitalManagementSystem.admin.dtos.CreateStaffRequest;
import com.vamshi.HospitalManagementSystem.admin.dtos.StaffSummaryResponse;
import com.vamshi.HospitalManagementSystem.common.enums.Role;
import com.vamshi.HospitalManagementSystem.doctor.entities.DoctorProfileEntity;
import com.vamshi.HospitalManagementSystem.doctor.repositories.DoctorProfileRepository;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;
import com.vamshi.HospitalManagementSystem.user.repositories.UserRepository;

@ExtendWith(MockitoExtension.class)
class AdminServiceImplTest {

    // Fake dependencies used by createStaff for a DOCTOR
    @Mock
    UserRepository userRepository;
    @Mock
    PasswordEncoder passwordEncoder;
    @Mock
    StaffIdGeneratorService staffIdGenerator;
    @Mock
    DoctorProfileRepository doctorProfileRepository;

    // Real class under test
    @InjectMocks
    AdminServiceImpl adminService;

    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 3, 10, 30);

    @Test
    void createStaff_withValidDoctorRequest_returnsStaffSummary() {
        // ---------- Arrange ----------
        CreateStaffRequest req = new CreateStaffRequest(
                "vamshi", "test@123", Role.DOCTOR, "9400000001", "test@gmail.com");

        // What the repository "returns" after saving (hardcoded)
        UserEntity saved = UserEntity.builder()
                .name("vamshi")
                .email("test@gmail.com")
                .password("hashed-pw")
                .staffId("DOC-001")
                .phoneNumber("9400000001")
                .role(Role.DOCTOR)
                .isActive(true)
                .createdAt(T1)
                .build();

        when(passwordEncoder.encode("test@123")).thenReturn("hashed-pw");
        when(staffIdGenerator.generateStaffId(Role.DOCTOR)).thenReturn("DOC-001");
        when(userRepository.save(any(UserEntity.class))).thenReturn(saved);

        // ---------- Act ----------
        StaffSummaryResponse response = adminService.createStaff(req);

        // ---------- Assert: the returned response ----------
        assertEquals("vamshi", response.getName());
        assertEquals("DOC-001", response.getStaffId());
        assertEquals("test@gmail.com", response.getEmail());
        assertEquals("DOCTOR", response.getRole());

        // ---------- Assert: what the service SENT to the repository ----------
        ArgumentCaptor<UserEntity> userCaptor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).save(userCaptor.capture());

        UserEntity sent = userCaptor.getValue();
        assertEquals("vamshi", sent.getName());
        assertEquals("hashed-pw", sent.getPassword()); // password was hashed, not raw
        assertEquals("DOC-001", sent.getStaffId());
        assertEquals(Role.DOCTOR, sent.getRole());

        // ---------- Assert: doctor profile saved exactly once ----------
        ArgumentCaptor<DoctorProfileEntity> profileCaptor = ArgumentCaptor.forClass(DoctorProfileEntity.class);
        verify(doctorProfileRepository).save(profileCaptor.capture());

        DoctorProfileEntity sentProfile = profileCaptor.getValue();
        UserEntity profileUser = sentProfile.getUser();
        assertEquals("vamshi", profileUser.getName());
        assertEquals("DOC-001", profileUser.getStaffId());
        assertEquals("test@gmail.com", profileUser.getEmail());
        assertEquals(Role.DOCTOR, profileUser.getRole());
    }
}