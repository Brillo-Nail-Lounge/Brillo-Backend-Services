package com.brillo.booking.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "bookings")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Booking {

    @Id
    private String id;

    /**
     * Customer id from the auth-service JWT. The column is customer_id so it
     * does not collide with the legacy bigint user_id column.
     */
    @Column(name = "customer_id", nullable = false)
    private String userId;

    @Column(name = "customer_name")
    private String customerName;

    @Column(name = "customer_email")
    private String customerEmail;

    @Column(name = "service_id")
    private Long serviceId;

    @Column(name = "service_name")
    private String serviceName;

    @Column(name = "service_description")
    private String serviceDescription;

    @Column(name = "stylist_name")
    private String stylistName;

    @Column(name = "price_amount", precision = 10, scale = 2)
    private BigDecimal priceAmount;

    @Column(name = "appointment_date", nullable = false)
    private String date;

    @Column(name = "appointment_time", nullable = false)
    private String time;

    @Column(nullable = false)
    private String status;

    @Column(name = "staff_status")
    private String staffStatus;

    @Column(name = "assigned_staff_id")
    private String assignedStaffId;

    @Column(name = "checked_in_at")
    private Instant checkedInAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "created_at")
    private Instant createdAt;
}
