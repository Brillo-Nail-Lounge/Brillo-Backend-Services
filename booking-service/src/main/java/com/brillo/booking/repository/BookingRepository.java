package com.brillo.booking.repository;

import com.brillo.booking.entity.Booking;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, String> {

    List<Booking> findByUserIdAndStatusNotAndDateBetweenOrderByDateAscTimeAsc(
            String userId, String status, String start, String end);

    List<Booking> findByUserIdAndStatusAndDateGreaterThanEqualOrderByDateAscTimeAsc(
            String userId, String status, String date);

    Optional<Booking> findFirstByUserIdAndStatusAndDateGreaterThanEqualOrderByDateAscTimeAsc(
            String userId, String status, String date);

    boolean existsByUserIdAndServiceIdAndDateAndTimeAndStatusNot(
            String userId, Long serviceId, String date, String time, String status);

    Optional<Booking> findByIdAndUserId(String id, String userId);
}
