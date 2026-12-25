package com.brillo.booking.service;

import com.brillo.booking.client.AddOnSnapshot;
import com.brillo.booking.client.CatalogClient;
import com.brillo.booking.client.ServiceSnapshot;
import com.brillo.booking.dto.BookingDto;
import com.brillo.booking.dto.CreateBookingRequest;
import com.brillo.booking.entity.Booking;
import com.brillo.booking.exception.ApiException;
import com.brillo.booking.repository.BookingRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class BookingService {

    private static final Pattern DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Pattern TIME_PATTERN = Pattern.compile(
            "^(0?[1-9]|1[0-2]):[0-5]\\d\\s?(AM|PM)$", Pattern.CASE_INSENSITIVE);
    private static final Set<String> CANCELLABLE_STAFF_STATUSES =
            Set.of("REQUESTED", "CONFIRMED", "UPCOMING");

    private final BookingRepository bookingRepository;
    private final CatalogClient catalogClient;

    public BookingService(BookingRepository bookingRepository, CatalogClient catalogClient) {
        this.bookingRepository = bookingRepository;
        this.catalogClient = catalogClient;
    }

    @Transactional
    public BookingDto create(String userId, String email, String name, CreateBookingRequest request) {
        String rawServiceId = request == null || request.serviceId() == null
                ? ""
                : request.serviceId().trim();
        String date = request == null || request.date() == null ? "" : request.date().trim();
        String time = request == null || request.time() == null
                ? ""
                : request.time().trim().toUpperCase(Locale.ROOT);

        if (rawServiceId.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please choose a service.");
        }
        if (!DATE_PATTERN.matcher(date).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please choose a valid date.");
        }
        if (!TIME_PATTERN.matcher(time).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please choose a valid time slot.");
        }

        long serviceId;
        try {
            serviceId = Long.parseLong(rawServiceId);
        } catch (NumberFormatException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Service not found.");
        }

        LocalDate parsedDate;
        try {
            parsedDate = LocalDate.parse(date);
        } catch (DateTimeParseException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please choose a valid date.");
        }
        if (parsedDate.isBefore(LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot book a date in the past.");
        }

        ServiceSnapshot service = catalogClient.getService(serviceId);
        List<Long> addOnIds = parseAddOnIds(request);
        List<AddOnSnapshot> addOns = addOnIds.isEmpty()
                ? List.of()
                : catalogClient.getAddOns(addOnIds);

        double addOnTotal = addOns.stream().mapToDouble(AddOnSnapshot::price).sum();
        String serviceDescription = service.description();
        if (!addOns.isEmpty()) {
            String addOnNames = addOns.stream()
                    .map(AddOnSnapshot::name)
                    .collect(Collectors.joining(", "));
            serviceDescription = serviceDescription.isBlank()
                    ? "Add-ons: " + addOnNames
                    : serviceDescription + " Add-ons: " + addOnNames;
        }

        boolean duplicate = bookingRepository
                .existsByUserIdAndServiceIdAndDateAndTimeAndStatusNot(
                        userId, serviceId, date, time, "CANCELLED");
        if (duplicate) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "'" + service.name() + "' is already booked on this day at " + time + ".");
        }

        Booking booking = Booking.builder()
                .id("bkg_" + UUID.randomUUID())
                .userId(userId)
                .customerName(customerName(name, email))
                .customerEmail(email)
                .serviceId(serviceId)
                .serviceName(service.name())
                .serviceDescription(serviceDescription)
                .stylistName(service.stylistName())
                .priceAmount(BigDecimal.valueOf(service.price() + addOnTotal))
                .date(date)
                .time(time)
                .status("UPCOMING")
                .staffStatus("UPCOMING")
                .createdAt(Instant.now())
                .build();

        bookingRepository.save(booking);
        return BookingDto.from(booking);
    }

    @Transactional(readOnly = true)
    public List<BookingDto> list(String userId, String start, String end) {
        String rangeStart = start == null ? "" : start.trim();
        String rangeEnd = end == null ? "" : end.trim();

        if (!DATE_PATTERN.matcher(rangeStart).matches()
                || !DATE_PATTERN.matcher(rangeEnd).matches()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "start and end must use YYYY-MM-DD.");
        }
        if (rangeStart.compareTo(rangeEnd) > 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "start cannot be after end.");
        }

        return bookingRepository
                .findByUserIdAndStatusNotAndDateBetweenOrderByDateAscTimeAsc(
                        userId, "CANCELLED", rangeStart, rangeEnd)
                .stream()
                .map(BookingDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public BookingDto upcoming(String userId) {
        return bookingRepository
                .findFirstByUserIdAndStatusAndDateGreaterThanEqualOrderByDateAscTimeAsc(
                        userId, "UPCOMING", LocalDate.now().toString())
                .map(BookingDto::from)
                .orElse(null);
    }

    @Transactional
    public void cancel(String userId, String bookingId) {
        Booking booking = bookingRepository.findByIdAndUserId(bookingId, userId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "Booking not found."));

        if (!"UPCOMING".equals(booking.getStatus())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Booking not found.");
        }
        if (booking.getStaffStatus() != null
                && !CANCELLABLE_STAFF_STATUSES.contains(booking.getStaffStatus())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Booking not found.");
        }

        booking.setStatus("CANCELLED");
        booking.setStaffStatus("CANCELLED");
        bookingRepository.save(booking);
    }

    private static List<Long> parseAddOnIds(CreateBookingRequest request) {
        if (request == null || request.addOnIds() == null) {
            return List.of();
        }
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        for (String raw : request.addOnIds()) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            try {
                ids.add(Long.parseLong(raw.trim()));
            } catch (NumberFormatException ex) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "One or more selected add-ons are unavailable.");
            }
        }
        return List.copyOf(ids);
    }

    private static String customerName(String name, String email) {
        if (name != null && !name.isBlank()) {
            return name.trim();
        }
        if (email != null && email.contains("@")) {
            return email.substring(0, email.indexOf('@'));
        }
        return "Brillo Client";
    }
}
