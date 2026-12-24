package com.brillo.staff.repository;

import com.brillo.staff.entity.Refund;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

public interface RefundRepository extends JpaRepository<Refund, String> {

    List<Refund> findByPaymentIdOrderByCreatedAtAscIdAsc(String paymentId);

    List<Refund> findByPaymentIdInOrderByCreatedAtAscIdAsc(Collection<String> paymentIds);

    @Query("select coalesce(sum(r.amount), 0) from Refund r where r.paymentId = :paymentId")
    BigDecimal sumAmountByPaymentId(@Param("paymentId") String paymentId);
}
