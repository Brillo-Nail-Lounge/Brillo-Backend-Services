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
@Table(name = "invoices")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Invoice {

    @Id
    private String id;

    @Column(name = "treatment_id", nullable = false, unique = true)
    private String treatmentId;

    @Column(name = "invoice_number")
    private String invoiceNumber;

    @Column(name = "billing_date")
    private String billingDate;

    @Column(name = "customer_name")
    private String customerName;

    @Column(name = "payment_status")
    private String paymentStatus;

    @Column(name = "payment_mode")
    private String paymentMode;

    private BigDecimal discount;

    @Column(name = "cgst_rate", precision = 6, scale = 4)
    private BigDecimal cgstRate;

    @Column(name = "sgst_rate", precision = 6, scale = 4)
    private BigDecimal sgstRate;
}
