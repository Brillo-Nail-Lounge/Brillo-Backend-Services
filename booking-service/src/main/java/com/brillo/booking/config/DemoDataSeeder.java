package com.brillo.booking.config;

import com.brillo.booking.entity.Booking;
import com.brillo.booking.entity.Invoice;
import com.brillo.booking.entity.InvoiceLineItem;
import com.brillo.booking.entity.Treatment;
import com.brillo.booking.repository.BookingRepository;
import com.brillo.booking.repository.InvoiceLineItemRepository;
import com.brillo.booking.repository.InvoiceRepository;
import com.brillo.booking.repository.TreatmentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Seeds the demo treatments, invoices and upcoming booking for the demo
 * customer so a fresh database matches the data the apps were designed with.
 */
@Configuration
public class DemoDataSeeder {

    private static final BigDecimal TAX_RATE = new BigDecimal("0.025");

    @Bean
    CommandLineRunner seedDemoData(
            BookingRepository bookingRepository,
            TreatmentRepository treatmentRepository,
            InvoiceRepository invoiceRepository,
            InvoiceLineItemRepository invoiceLineItemRepository,
            @Value("${brillo.demo-data.enabled:true}") boolean enabled) {
        return args -> {
            if (!enabled) {
                return;
            }

            if (treatmentRepository.count() == 0) {
                treatmentRepository.saveAll(List.of(
                        treatment("trt_001", "Gel Manicure & Pedicure",
                                "Signature care package", "Sarah Jenkins",
                                "May 12, 2026", "10:00 AM", "UPCOMING", 2200,
                                "Shade selected: Rose Quartz"),
                        treatment("trt_002", "Acrylic Extensions",
                                "Full set with custom shaping", "Mia Kapoor",
                                "Apr 18, 2026", "4:30 PM", "COMPLETED", 2500,
                                "Aftercare: cuticle oil twice daily"),
                        treatment("trt_003", "Spa Manicure",
                                "Exfoliation, mask, and massage", "Olivia Chen",
                                "Mar 30, 2026", "12:15 PM", "COMPLETED", 1500,
                                "Loyalty points earned: 150"),
                        treatment("trt_004", "Nail Art Touch-up",
                                "Custom detail work", "Sarah Jenkins",
                                "Jun 02, 2026", "3:00 PM", "UPCOMING", 850,
                                "Design reference saved with booking"),
                        treatment("trt_005", "Classic Pedicure",
                                "Nail shaping, cuticle care, and polish", "Emma Rossi",
                                "Feb 14, 2026", "11:00 AM", "COMPLETED", 1000,
                                "Shade used: Velvet Merlot")));

                invoiceRepository.saveAll(List.of(
                        invoice("inv_trt_002", "trt_002", "INV-BR-2026-0418",
                                "Apr 18, 2026", "Anna", "Paid", "UPI"),
                        invoice("inv_trt_003", "trt_003", "INV-BR-2026-0330",
                                "Mar 30, 2026", "Anna", "Paid", "Credit Card"),
                        invoice("inv_trt_005", "trt_005", "INV-BR-2026-0214",
                                "Feb 14, 2026", "Anna", "Paid", "Debit Card")));

                invoiceLineItemRepository.saveAll(List.of(
                        lineItem("inv_trt_002", "Acrylic extensions full set", 1900, 0),
                        lineItem("inv_trt_002", "Custom shaping", 280, 1),
                        lineItem("inv_trt_002", "Gel top coat", 200.95, 2),
                        lineItem("inv_trt_003", "Spa manicure service", 1100, 0),
                        lineItem("inv_trt_003", "Hydrating mask", 180, 1),
                        lineItem("inv_trt_003", "Hand massage", 148.57, 2),
                        lineItem("inv_trt_005", "Classic pedicure", 800, 0),
                        lineItem("inv_trt_005", "Premium polish", 152.38, 1)));
            }

            if (bookingRepository.count() == 0) {
                bookingRepository.save(Booking.builder()
                        .id("bkg_demo_001")
                        .userId("usr_demo_anna")
                        .customerName("Anna")
                        .customerEmail("anna@example.com")
                        .serviceId(1L)
                        .serviceName("Classic Manicure")
                        .serviceDescription("Nail shaping, cuticle care, and polish.")
                        .stylistName("Sarah Jenkins")
                        .priceAmount(new BigDecimal("850.00"))
                        .date(LocalDate.now().plusDays(2).toString())
                        .time("10:00 AM")
                        .status("UPCOMING")
                        .staffStatus("UPCOMING")
                        .createdAt(Instant.now())
                        .build());
            }
        };
    }

    private static Treatment treatment(
            String id,
            String name,
            String packageName,
            String stylistName,
            String date,
            String time,
            String status,
            double price,
            String note) {
        return Treatment.builder()
                .id(id)
                .userId("usr_demo_anna")
                .name(name)
                .packageName(packageName)
                .stylistName(stylistName)
                .date(date)
                .time(time)
                .status(status)
                .priceAmount(BigDecimal.valueOf(price))
                .note(note)
                .build();
    }

    private static Invoice invoice(
            String id,
            String treatmentId,
            String invoiceNumber,
            String billingDate,
            String customerName,
            String paymentStatus,
            String paymentMode) {
        return Invoice.builder()
                .id(id)
                .treatmentId(treatmentId)
                .invoiceNumber(invoiceNumber)
                .billingDate(billingDate)
                .customerName(customerName)
                .paymentStatus(paymentStatus)
                .paymentMode(paymentMode)
                .discount(BigDecimal.ZERO)
                .cgstRate(TAX_RATE)
                .sgstRate(TAX_RATE)
                .build();
    }

    private static InvoiceLineItem lineItem(
            String invoiceId, String description, double amount, int sortOrder) {
        return InvoiceLineItem.builder()
                .invoiceId(invoiceId)
                .description(description)
                .amount(BigDecimal.valueOf(amount))
                .sortOrder(sortOrder)
                .build();
    }
}
