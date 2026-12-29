package com.vamshi.HospitalManagementSystem.appointment.repositories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.vamshi.HospitalManagementSystem.appointment.entities.AppointmentEntity;
import com.vamshi.HospitalManagementSystem.common.enums.Role;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;
import com.vamshi.HospitalManagementSystem.user.repositories.UserRepository;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
public class AppointmentRepositoryTest {
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @Autowired
    UserRepository userRepository;

    @Autowired
    AppointmentRepository appointmentRepository;

    @Autowired
    TestEntityManager testManager;

    private UserEntity patient1;
    private UserEntity patient2;
    private UserEntity doctor;
    private UserEntity receptionist;

    @BeforeEach
    public void initialize() {
        UserEntity user1 = UserEntity.builder()
                .name("patient")
                .password("pass")
                .phoneNumber("9087654321")
                .role(Role.PATIENT)
                .isActive(true)
                .build();

        UserEntity user4 = UserEntity.builder()
                .name("patient_2")
                .password("pass")
                .phoneNumber("9087654221")
                .role(Role.PATIENT)
                .isActive(true)
                .build();

        UserEntity user2 = UserEntity.builder()
                .name("doctor")
                .password("pass")
                .staffId("Doc-01")
                .role(Role.DOCTOR)
                .isActive(true)
                .build();

        UserEntity user3 = UserEntity.builder()
                .name("receptionist")
                .password("pass")
                .staffId("REC-01")
                .role(Role.RECEPTIONIST)
                .isActive(true)
                .build();

        patient1 = userRepository.save(user1);
        patient2 = userRepository.save(user4);
        doctor = userRepository.save(user2);
        receptionist = userRepository.save(user3);
    }

    @Test
    public void return_Appointment_if_exists_by_patientId() {
        // Arrange
        AppointmentEntity appointment1 = AppointmentEntity.builder()
                .patient(patient1)
                .doctor(doctor)
                .createdBy(receptionist)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .build();

        AppointmentEntity appointment2 = AppointmentEntity.builder()
                .patient(patient2)
                .doctor(doctor)
                .createdBy(receptionist)
                .scheduledAt(LocalDateTime.now().plusDays(3))
                .build();

        AppointmentEntity saved1 = appointmentRepository.save(appointment1);
        appointmentRepository.save(appointment2);

        testManager.flush();
        testManager.clear();

        // Act
        List<AppointmentEntity> res = appointmentRepository.findByPatientId(patient1.getId());

        // Assert
        assertEquals(1, res.size());
        AppointmentEntity response = res.get(0);

        assertEquals(saved1.getId(), response.getId());
        assertEquals(saved1.getPatient().getId(), response.getPatient().getId());
        assertEquals(saved1.getDoctor().getId(), response.getDoctor().getId());
        // So on
    }

    @Test
    public void return_true_if_appointment_exists_with_patientId_and_doctorId() {
        // Arrange
        AppointmentEntity appointment = AppointmentEntity.builder()
                .patient(patient1)
                .doctor(doctor)
                .createdBy(receptionist)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .build();

        appointmentRepository.save(appointment);
        testManager.flush();
        testManager.clear();

        // Act
        boolean res = appointmentRepository.existsByPatientIdAndDoctorId(patient1.getId(), doctor.getId());

        // Assert
        assertTrue(res);
    }

    @Test
    public void return_false_if_appointment_not_exists_with_patientId_and_doctorId() {
        // Arrange
        AppointmentEntity appointment1 = AppointmentEntity.builder()
                .patient(patient1)
                .doctor(doctor)
                .createdBy(receptionist)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .build();

        UserEntity user = UserEntity.builder()
                .name("doctor-2")
                .password("pass")
                .staffId("Doc-02")
                .role(Role.DOCTOR)
                .isActive(true)
                .build();

        UserEntity doctor2 = userRepository.save(user);

        AppointmentEntity appointment2 = AppointmentEntity.builder()
                .patient(patient2)
                .doctor(doctor2)
                .createdBy(receptionist)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .build();

        appointmentRepository.save(appointment1);
        appointmentRepository.save(appointment2);
        testManager.flush();
        testManager.clear();

        // Act
        boolean res = appointmentRepository.existsByPatientIdAndDoctorId(patient2.getId(), doctor.getId());

        // Assert
        assertFalse(res);
    }
}
