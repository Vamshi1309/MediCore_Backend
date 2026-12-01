package com.vamshi.HospitalManagementSystem.notification.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.vamshi.HospitalManagementSystem.notification.entities.DeviceRegistrationEntity;

@Repository
public interface DeviceRegistrationRepository extends JpaRepository<DeviceRegistrationEntity, UUID> {

    Optional<DeviceRegistrationEntity> findByInstallationId(String installationId);

    @Query("select d.installationId from DeviceRegistrationEntity d where d.user.id in :userIds")
    List<String> findInstallationIdsByUserIds(@Param("userIds") Collection<UUID> userIds);

    @Transactional
    @Modifying
    @Query("delete from DeviceRegistrationEntity d where d.installationId in :installationIds")
    int deleteByInstallationIds(@Param("installationIds") Collection<String> installationIds);

    @Transactional
    @Modifying
    @Query("delete from DeviceRegistrationEntity d where d.user.id = :userId")
    int deleteAllByUserId(@Param("userId") UUID userId);
}
