package com.brillo.staff.repository;

import com.brillo.staff.entity.Payment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, String> {

    List<Payment> findByBookingIdOrderByCreatedAtAscIdAsc(String bookingId);

    List<Payment> findByBookingIdInOrderByCreatedAtAscIdAsc(Collection<String> bookingIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> findByIdForUpdate(@Param("id") String id);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.bookingId = :bookingId")
    BigDecimal sumAmountByBookingId(@Param("bookingId") String bookingId);
}
