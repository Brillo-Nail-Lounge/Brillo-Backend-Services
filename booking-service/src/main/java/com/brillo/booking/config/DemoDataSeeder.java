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
import java.util.Set;

/**
 * Seeds demo treatments, invoices and the upcoming booking for the demo
 * customer using the Luxe Prism Studio brochure menu. Legacy demo rows are
 * replaced automatically so local databases show the brochure data.
 */
@Configuration
public class DemoDataSeeder {

    private static final BigDecimal TAX_RATE = new BigDecimal("0.025");
    private static final String DEMO_USER_ID = "usr_demo_anna";
    private static final String STYLIST = "Smriti Bhaskaram";
    private static final Set<String> LEGACY_TREATMENT_NAMES = Set.of(
            "Gel Manicure & Pedicure",
            "Acrylic Extensions",
            "Spa Manicure",
            "Nail Art Touch-up",
            "Classic Pedicure");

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

            boolean hasLegacyTreatments = treatmentRepository.findAll().stream()
                    .anyMatch(treatment -> LEGACY_TREATMENT_NAMES.contains(treatment.getName()));
            if (treatmentRepository.count() == 0 || hasLegacyTreatments) {
                invoiceLineItemRepository.deleteAllInBatch();
                invoiceRepository.deleteAllInBatch();
                treatmentRepository.deleteAllInBatch();

                treatmentRepository.saveAll(List.of(
                        treatment("trt_001", "Bridal Makeup",
                                "Bold Eye & Lip", "Dec 30, 2026", "10:00 AM",
                                "UPCOMING", 28599,
                                "Trial booked for reception look"),
                        treatment("trt_002", "Nail Acrylic/Gel Extension",
                                "Medium", "Dec 12, 2026", "4:30 PM",
                                "COMPLETED", 2199,
                                "Matt top coat • cuticle oil included"),
                        treatment("trt_003", "Glow/Dewy Makeup",
                                "Light Eye & Lip", "Nov 20, 2026", "12:15 PM",
                                "COMPLETED", 4099,
                                "MAC product upgrade selected"),
                        treatment("trt_004", "Hair Curling",
                                "Wavy", "Dec 28, 2026", "3:00 PM",
                                "UPCOMING", 1699,
                                "Heat protection serum added"),
                        treatment("trt_005", "Premium Saree Draping / Dupatta Setting",
                                "Saree Draping", "Oct 14, 2026", "11:00 AM",
                                "COMPLETED", 799,
                                "Draped with pleats pinned")));

                invoiceRepository.saveAll(List.of(
                        invoice("inv_trt_002", "trt_002", "INV-LPS-2026-1212",
                                "Dec 12, 2026", "Anna", "Paid", "UPI"),
                        invoice("inv_trt_003", "trt_003", "INV-LPS-2026-1120",
                                "Nov 20, 2026", "Anna", "Paid", "Credit Card"),
                        invoice("inv_trt_005", "trt_005", "INV-LPS-2026-1014",
                                "Oct 14, 2026", "Anna", "Paid", "Debit Card")));

                invoiceLineItemRepository.saveAll(List.of(
                        lineItem("inv_trt_002", "Nail Acrylic/Gel Extension (Medium)", 1880.00, 0),
                        lineItem("inv_trt_002", "Cuticle care & finishing", 214.29, 1),
                        lineItem("inv_trt_003", "Glow/Dewy Makeup (Light Eye & Lip)", 3513.81, 0),
                        lineItem("inv_trt_003", "MAC product upgrade", 390.00, 1),
                        lineItem("inv_trt_005", "Premium Saree Draping / Dupatta Setting", 760.95, 0)));
            }

            boolean hasLegacyDemoBooking = bookingRepository.findById("bkg_demo_001")
                    .map(booking -> !"Bridal Makeup".equals(booking.getServiceName()))
                    .orElse(false);
            if (bookingRepository.count() == 0 || hasLegacyDemoBooking) {
                bookingRepository.save(Booking.builder()
                        .id("bkg_demo_001")
                        .userId(DEMO_USER_ID)
                        .customerName("Anna")
                        .customerEmail("anna@example.com")
                        .serviceId(1L)
                        .serviceName("Bridal Makeup")
                        .serviceDescription(
                                "Signature bridal artistry with premium products and a flawless long-wear base. Bold Eye & Lip.")
                        .stylistName(STYLIST)
                        .priceAmount(new BigDecimal("28599.00"))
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
            String date,
            String time,
            String status,
            double price,
            String note) {
        return Treatment.builder()
                .id(id)
                .userId(DEMO_USER_ID)
                .name(name)
                .packageName(packageName)
                .stylistName(STYLIST)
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
