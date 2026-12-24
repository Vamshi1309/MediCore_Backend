package com.vamshi.HospitalManagementSystem.pharmacy.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.vamshi.HospitalManagementSystem.appointment.entities.AppointmentEntity;
import com.vamshi.HospitalManagementSystem.appointment.repositories.AppointmentRepository;
import com.vamshi.HospitalManagementSystem.common.enums.AppointmentStatus;
import com.vamshi.HospitalManagementSystem.common.enums.Role;
import com.vamshi.HospitalManagementSystem.exceptions.BadRequestException;
import com.vamshi.HospitalManagementSystem.inventory.entities.MedicineEntity;
import com.vamshi.HospitalManagementSystem.inventory.repositories.InventoryRepository;
import com.vamshi.HospitalManagementSystem.pharmacy.dtos.DispenseItemRequest;
import com.vamshi.HospitalManagementSystem.pharmacy.dtos.DispenseMedicineRequest;
import com.vamshi.HospitalManagementSystem.pharmacy.dtos.DispenseResponse;
import com.vamshi.HospitalManagementSystem.pharmacy.repositories.DispenseRepository;
import com.vamshi.HospitalManagementSystem.prescription.entities.PrescriptionEntity;
import com.vamshi.HospitalManagementSystem.prescription.repositories.PrescriptionRepository;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;
import com.vamshi.HospitalManagementSystem.user.repositories.UserRepository;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
        "jwt.secret=test-only-secret-test-only-secret-test-only-test-secret-0123456789",
        "admin.phone=9999999990",
        "admin.password=test-only-admin-password",
        "aws.s3.bucket-name=test-only-bucket",
        "fast2sms.api-key=test-only-key"
})
class PharmacyServiceImplConcurrencyTest {
    static {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
    }

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    private UserEntity doctor;
    private UserEntity patient;
    private UserEntity pharmacist;
    private AppointmentEntity appointment1;
    private AppointmentEntity appointment2;
    private PrescriptionEntity prescription1;
    private PrescriptionEntity prescription2;
    private MedicineEntity medicine;

    @Autowired
    private PharmacyService pharmacyService;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PrescriptionRepository prescriptionRepository;

    @Autowired
    private InventoryRepository inventoryRepository;

    @Autowired
    private DispenseRepository dispenseRepository;

    @BeforeEach
    void createTestData() {
        pharmacist = saveUser("Test Pharmacist", Role.PHARMACIST);
        doctor = saveUser("Test Doctor", Role.DOCTOR);
        patient = saveUser("Test Patient", Role.PATIENT);

        appointment1 = saveAppointment();
        appointment2 = saveAppointment();
        prescription1 = savePrescription(appointment1);
        prescription2 = savePrescription(appointment2);

        medicine = inventoryRepository.save(
                MedicineEntity.builder()
                        .medicineName("TestMedicine-" + shortId())
                        .quantity(1)
                        .unit("tablet")
                        .expiryDate(LocalDate.now().plusYears(1))
                        .price(10.0)
                        .addedBy(pharmacist)
                        .build());
    }

    @AfterEach
    void deleteTestData() {
        dispenseRepository.deleteAll(
                dispenseRepository.findByPatientIdOrderByDispensedAtDesc(patient.getId()));
        prescriptionRepository.deleteAll(List.of(prescription1, prescription2));
        appointmentRepository.deleteAll(List.of(appointment1, appointment2));
        inventoryRepository.deleteById(medicine.getId());
        userRepository.deleteAll(List.of(pharmacist, doctor, patient));
    }

    private DispenseMedicineRequest requestFor(UUID prescriptionId) {
        DispenseItemRequest item = DispenseItemRequest.builder().medicineId(medicine.getId()).quantityDispensed(1)
                .build();
        item.setMedicineId(medicine.getId());
        item.setQuantityDispensed(1);

        DispenseMedicineRequest request = new DispenseMedicineRequest();
        request.setPrescriptionId(prescriptionId);
        request.setItems(List.of(item));
        request.setNotes("Concurrency Test");

        return request;
    }

    private Callable<DispenseResponse> dispenseTask(
            UUID prescriptionId, CountDownLatch bothReady, CountDownLatch startGate) {
        String pharmacistStaffId = pharmacist.getStaffId();

        return () -> {
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(pharmacistStaffId, null,
                            AuthorityUtils.createAuthorityList("ROLE_PHARMACIST")));

            try {
                bothReady.countDown();
                startGate.await();
                return pharmacyService.dispenseMedicine(requestFor(prescriptionId));
            } finally {
                SecurityContextHolder.clearContext();
            }
        };
    }

    @RepeatedTest(10)
    void twoThreadsDispensingTheLastUnit_exactlyOneSucceeds_andStockNeverGoesBelowZero() throws Exception {
        CountDownLatch bothReady = new CountDownLatch(2);
        CountDownLatch startGate = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        List<DispenseResponse> successes = new ArrayList<>();
        List<Throwable> failures = new ArrayList<>();

        try {
            Future<DispenseResponse> first = pool.submit(
                    dispenseTask(prescription1.getId(), bothReady, startGate));
            Future<DispenseResponse> second = pool.submit(
                    dispenseTask(prescription2.getId(), bothReady, startGate));

            if (!bothReady.await(10, TimeUnit.SECONDS)) {
                throw new AssertionError("The two worker threads did not became ready within 10 seconds");
            }
            startGate.countDown();

            for (Future<DispenseResponse> future : List.of(first, second)) {
                try {
                    successes.add(future.get(30, TimeUnit.SECONDS));
                } catch (ExecutionException e) {
                    failures.add(e.getCause());
                }
            }
        } finally {
            pool.shutdownNow();
        }

        int finalStock = inventoryRepository.findById(medicine.getId()).orElseThrow().getQuantity();
        int dispenseRecords = dispenseRepository.findByPatientIdOrderByDispensedAtDesc(patient.getId()).size();

        SoftAssertions.assertSoftly(soft -> {
            soft.assertThat(successes)
                    .as("dispenses that succeeded (only 1 unit existed)")
                    .hasSize(1);
            soft.assertThat(failures)
                    .as("dispenses that failed: %s", failures)
                    .hasSize(1);
            soft.assertThat(failures)
                    .as("every failure must be 'Insufficient stock' or an optimistic-lock conflict: %s", failures)
                    .allMatch(PharmacyServiceImplConcurrencyTest::isStockConflict);
            soft.assertThat(finalStock)
                    .as("final stock")
                    .isEqualTo(0);
            soft.assertThat(dispenseRecords)
                    .as("dispense records saved (= units that really left the pharmacy)")
                    .isEqualTo(1);
        });
    }

    private static boolean isStockConflict(Throwable failure) {
        for (Throwable t = failure; t != null; t = t.getCause()) {
            if (t instanceof BadRequestException && "Insufficient stock".equals(t.getMessage())) {
                return true;
            }
            if (t instanceof OptimisticLockingFailureException
                    || t instanceof jakarta.persistence.OptimisticLockException) {
                return true;
            }
        }
        return false;
    }

    private static String shortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private UserEntity saveUser(String name, Role role) {
        String id = shortId();
        boolean isPatient = role == Role.PATIENT;

        return userRepository.save(
                UserEntity.builder()
                        .name(name)
                        .email(id + "@test.example")
                        .password("not-used-in-this-test")
                        .staffId(isPatient ? null : "TST-" + id)
                        .phoneNumber(isPatient ? "TST-" + id : null)
                        .role(role)
                        .isActive(true)
                        .build());
    }

    private AppointmentEntity saveAppointment() {
        return appointmentRepository.save(
                AppointmentEntity.builder()
                        .doctor(doctor)
                        .patient(patient)
                        .scheduledAt(LocalDateTime.now())
                        .status(AppointmentStatus.COMPLETED)
                        .build());
    }

    private PrescriptionEntity savePrescription(AppointmentEntity appointment) {
        return prescriptionRepository.save(
                PrescriptionEntity.builder()
                        .appointment(appointment)
                        .patient(patient)
                        .doctor(doctor)
                        .notes("test prescription")
                        .build());
    }
}