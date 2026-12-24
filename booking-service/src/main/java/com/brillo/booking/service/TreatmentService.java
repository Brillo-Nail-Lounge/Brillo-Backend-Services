package com.brillo.booking.service;

import com.brillo.booking.dto.InvoiceDto;
import com.brillo.booking.dto.InvoiceLineItemDto;
import com.brillo.booking.dto.TreatmentDto;
import com.brillo.booking.entity.Booking;
import com.brillo.booking.entity.Invoice;
import com.brillo.booking.entity.InvoiceLineItem;
import com.brillo.booking.entity.Treatment;
import com.brillo.booking.repository.BookingRepository;
import com.brillo.booking.repository.InvoiceLineItemRepository;
import com.brillo.booking.repository.InvoiceRepository;
import com.brillo.booking.repository.TreatmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class TreatmentService {

    private static final DateTimeFormatter DISPLAY_DATE =
            DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.ENGLISH);

    private final TreatmentRepository treatmentRepository;
    private final InvoiceRepository invoiceRepository;
    private final InvoiceLineItemRepository invoiceLineItemRepository;
    private final BookingRepository bookingRepository;

    public TreatmentService(
            TreatmentRepository treatmentRepository,
            InvoiceRepository invoiceRepository,
            InvoiceLineItemRepository invoiceLineItemRepository,
            BookingRepository bookingRepository) {
        this.treatmentRepository = treatmentRepository;
        this.invoiceRepository = invoiceRepository;
        this.invoiceLineItemRepository = invoiceLineItemRepository;
        this.bookingRepository = bookingRepository;
    }

    @Transactional(readOnly = true)
    public List<TreatmentDto> list(String userId) {
        List<Treatment> saved = treatmentRepository.findByUserIdOrderById(userId);
        Map<String, InvoiceDto> invoicesByTreatment = loadInvoices(saved);

        List<TreatmentDto> result = new ArrayList<>(
                upcomingBookingTreatments(userId, saved));

        for (Treatment treatment : saved) {
            result.add(new TreatmentDto(
                    treatment.getId(),
                    treatment.getName(),
                    treatment.getPackageName(),
                    treatment.getStylistName(),
                    treatment.getDate(),
                    treatment.getTime(),
                    treatment.getStatus(),
                    toDouble(treatment.getPriceAmount()),
                    treatment.getNote(),
                    invoicesByTreatment.get(treatment.getId())));
        }

        return result;
    }

    private List<TreatmentDto> upcomingBookingTreatments(
            String userId, List<Treatment> saved) {
        List<Booking> bookings = bookingRepository
                .findByUserIdAndStatusAndDateGreaterThanEqualOrderByDateAscTimeAsc(
                        userId, "UPCOMING", LocalDate.now().toString());

        Set<String> savedKeys = new HashSet<>();
        for (Treatment treatment : saved) {
            savedKeys.add(key(
                    treatment.getName(), treatment.getDate(), treatment.getTime()));
        }

        List<TreatmentDto> result = new ArrayList<>();
        for (Booking booking : bookings) {
            String displayDate = displayDate(booking.getDate());
            if (savedKeys.contains(key(
                    booking.getServiceName(), displayDate, booking.getTime()))) {
                continue;
            }

            result.add(new TreatmentDto(
                    booking.getId(),
                    booking.getServiceName(),
                    booking.getServiceDescription() == null
                            || booking.getServiceDescription().isBlank()
                                    ? "Scheduled appointment"
                                    : booking.getServiceDescription(),
                    booking.getStylistName(),
                    displayDate,
                    booking.getTime(),
                    booking.getStatus(),
                    toDouble(booking.getPriceAmount()),
                    "Scheduled via Brillo",
                    null));
        }
        return result;
    }

    private Map<String, InvoiceDto> loadInvoices(List<Treatment> treatments) {
        if (treatments.isEmpty()) {
            return Map.of();
        }

        List<String> treatmentIds = treatments.stream().map(Treatment::getId).toList();
        List<Invoice> invoices = invoiceRepository.findByTreatmentIdIn(treatmentIds);
        if (invoices.isEmpty()) {
            return Map.of();
        }

        List<String> invoiceIds = invoices.stream().map(Invoice::getId).toList();
        List<InvoiceLineItem> items = invoiceLineItemRepository
                .findByInvoiceIdInOrderByInvoiceIdAscSortOrderAscIdAsc(invoiceIds);

        Map<String, List<InvoiceLineItemDto>> itemsByInvoice = new HashMap<>();
        for (InvoiceLineItem item : items) {
            itemsByInvoice.computeIfAbsent(item.getInvoiceId(), key -> new ArrayList<>())
                    .add(new InvoiceLineItemDto(
                            item.getDescription(), toDouble(item.getAmount())));
        }

        Map<String, InvoiceDto> result = new HashMap<>();
        for (Invoice invoice : invoices) {
            result.put(invoice.getTreatmentId(), new InvoiceDto(
                    invoice.getInvoiceNumber(),
                    invoice.getBillingDate(),
                    invoice.getCustomerName(),
                    invoice.getPaymentStatus(),
                    invoice.getPaymentMode(),
                    itemsByInvoice.getOrDefault(invoice.getId(), List.of()),
                    toDouble(invoice.getDiscount()),
                    toDouble(invoice.getCgstRate()),
                    toDouble(invoice.getSgstRate())));
        }
        return result;
    }

    private static String displayDate(String isoDate) {
        if (isoDate == null || isoDate.isBlank()) {
            return "";
        }
        try {
            return LocalDate.parse(isoDate).format(DISPLAY_DATE);
        } catch (DateTimeParseException ex) {
            return isoDate;
        }
    }

    private static String key(String name, String date, String time) {
        return String.valueOf(name) + "|" + String.valueOf(date) + "|" + String.valueOf(time);
    }

    private static double toDouble(BigDecimal value) {
        return value == null ? 0.0 : value.doubleValue();
    }
}
