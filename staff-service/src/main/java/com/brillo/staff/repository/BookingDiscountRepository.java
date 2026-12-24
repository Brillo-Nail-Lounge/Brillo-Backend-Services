package com.brillo.staff.repository;

import com.brillo.staff.entity.BookingDiscount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

public interface BookingDiscountRepository extends JpaRepository<BookingDiscount, String> {

    List<BookingDiscount> findByBookingIdOrderByCreatedAtAscIdAsc(String bookingId);

    List<BookingDiscount> findByBookingIdInOrderByCreatedAtAscIdAsc(Collection<String> bookingIds);

    @Query("select coalesce(sum(d.amount), 0) from BookingDiscount d where d.bookingId = :bookingId")
    BigDecimal sumAmountByBookingId(@Param("bookingId") String bookingId);
}
