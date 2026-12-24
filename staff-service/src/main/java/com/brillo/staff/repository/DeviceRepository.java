package com.brillo.staff.repository;

import com.brillo.staff.entity.Device;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeviceRepository extends JpaRepository<Device, String> {

    Optional<Device> findByEnrollmentTokenHashAndStatus(String enrollmentTokenHash, String status);

    List<Device> findAllByOrderByCreatedAtDesc();
}
