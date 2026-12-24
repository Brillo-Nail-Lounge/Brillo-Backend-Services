package com.brillo.booking.repository;

import com.brillo.booking.entity.Treatment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TreatmentRepository extends JpaRepository<Treatment, String> {

    List<Treatment> findByUserIdOrderById(String userId);
}
