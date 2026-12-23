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

@Entity
@Table(name = "treatments")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Treatment {

    @Id
    private String id;

    @Column(name = "customer_id", nullable = false)
    private String userId;

    @Column(nullable = false)
    private String name;

    @Column(name = "package_name")
    private String packageName;

    @Column(name = "stylist_name")
    private String stylistName;

    @Column(name = "treatment_date")
    private String date;

    @Column(name = "treatment_time")
    private String time;

    private String status;

    @Column(name = "price_amount")
    private BigDecimal priceAmount;

    private String note;
}
