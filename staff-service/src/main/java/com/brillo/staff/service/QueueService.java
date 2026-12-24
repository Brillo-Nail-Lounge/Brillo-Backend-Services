package com.brillo.staff.service;

import com.brillo.staff.dto.AssignRequest;
import com.brillo.staff.dto.AssignResponse;
import com.brillo.staff.dto.AssignedBookingDto;
import com.brillo.staff.dto.BookingResponse;
import com.brillo.staff.dto.DiscountDto;
import com.brillo.staff.dto.PaymentDto;
import com.brillo.staff.dto.QueueBookingDto;
import com.brillo.staff.dto.QueueDetailResponse;
import com.brillo.staff.dto.QueueResponse;
import com.brillo.staff.dto.StatusUpdateRequest;
import com.brillo.staff.entity.Booking;
import com.brillo.staff.entity.StaffAccount;
import com.brillo.staff.exception.ApiException;
import com.brillo.staff.repository.BookingDiscountRepository;
import com.brillo.staff.repository.BookingRepository;
import com.brillo.staff.repository.PaymentRepository;
import com.brillo.staff.repository.RefundRepository;
import com.brillo.staff.repository.StaffAccountRepository;
import com.brillo.staff.security.StaffContext;
import com.brillo.staff.util.Details;
import com.brillo.staff.util.Money;
import com.brillo.staff.util.RequestMeta;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class QueueService {

    private static final Pattern DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    private static final Map<String, List<String>> STATUS_TRANSITIONS = Map.of(
            "REQUESTED", List.of("CONFIRMED", "CANCELLED", "NO_SHOW"),
            "CONFIRMED", List.of("CHECKED_IN", "CANCELLED", "NO_SHOW"),
            "UPCOMING", List.of("CONFIRMED", "CHECKED_IN", "CANCELLED", "NO_SHOW"),
            "CHECKED_IN", List.of("IN_SERVICE", "CANCELLED", "NO_SHOW"),
            "IN_SERVICE", List.of("COMPLETED"),
            "COMPLETED", List.of(),
            "CANCELLED", List.of(),
            "NO_SHOW", List.of());

    private static final Set<String> STYLIST_TRANSITIONS =
            Set.of("CHECKED_IN:IN_SERVICE", "IN_SERVICE:COMPLETED");

    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final BookingDiscountRepository discountRepository;
    private final StaffAccountRepository accountRepository;
    private final AuditService auditService;
    private final SseService sseService;
    private final TransactionTemplate transactionTemplate;

    public QueueService(
            BookingRepository bookingRepository,
            PaymentRepository paymentRepository,
            RefundRepository refundRepository,
            BookingDiscountRepository discountRepository,
            StaffAccountRepository accountRepository,
            AuditService auditService,
            SseService sseService,
            PlatformTransactionManager transactionManager) {
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.discountRepository = discountRepository;
        this.accountRepository = accountRepository;
        this.auditService = auditService;
        this.sseService = sseService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public QueueResponse getQueue(String dateParam) {
        String date = dateParam == null ? "" : dateParam.trim();
        if (date.isEmpty()) {
            date = LocalDate.now().toString();
        }
        if (!DATE_PATTERN.matcher(date).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "date must use YYYY-MM-DD.");
        }

        List<QueueBookingDto> bookings = bookingRepository
                .findByDateOrderByTimeAscIdAsc(date)
                .stream()
                .map(this::toQueueBooking)
                .toList();

        Map<String, Integer> counts = new LinkedHashMap<>();
        for (QueueBookingDto booking : bookings) {
            counts.merge(booking.status(), 1, Integer::sum);
        }
        return new QueueResponse(date, counts, bookings);
    }

    public QueueDetailResponse getQueueDetail(String bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "Booking not found."));

        List<PaymentDto> payments = paymentRepository
                .findByBookingIdOrderByCreatedAtAscIdAsc(bookingId)
                .stream()
                .map(payment -> PaymentDto.from(
                        payment,
                        refundRepository.sumAmountByPaymentId(payment.getId())))
                .toList();

        List<DiscountDto> discounts = discountRepository
                .findByBookingIdOrderByCreatedAtAscIdAsc(bookingId)
                .stream()
                .map(discount -> new DiscountDto(
                        discount.getId(),
                        Money.round(discount.getAmount()),
                        discount.getReason(),
                        discount.getAppliedBy(),
                        accountRepository.findById(discount.getAppliedBy())
                                .map(StaffAccount::getName)
                                .orElse(null),
                        discount.getCreatedAt()))
                .toList();

        return new QueueDetailResponse(toQueueBooking(booking), payments, discounts);
    }

    public BookingResponse updateStatus(
            String bookingId,
            StatusUpdateRequest body,
            StaffContext actor,
            HttpServletRequest request) {

        String nextStatus = body == null || body.status() == null
                ? ""
                : body.status().trim().toUpperCase(Locale.ROOT);
        if (nextStatus.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "status is required.");
        }
        String note = body == null || body.note() == null || body.note().isEmpty()
                ? null
                : (body.note().length() > 500
                        ? body.note().substring(0, 500)
                        : body.note());

        String ip = RequestMeta.clientIp(request);
        String userAgent = RequestMeta.userAgent(request);

        StatusOutcome outcome = transactionTemplate.execute(status -> {
            Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.NOT_FOUND, "Booking not found."));

            String currentStatus = booking.getStaffStatus();
            List<String> allowed = STATUS_TRANSITIONS.getOrDefault(currentStatus, List.of());
            if (!allowed.contains(nextStatus)) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "Cannot change booking status from " + currentStatus + " to " + nextStatus + ".");
            }

            if ("STYLIST".equals(actor.staffRole())) {
                if (!Objects.equals(booking.getAssignedStaffId(), actor.staffId())) {
                    throw new ApiException(
                            HttpStatus.FORBIDDEN,
                            "Stylists can only update bookings assigned to them.");
                }
                if (!STYLIST_TRANSITIONS.contains(currentStatus + ":" + nextStatus)) {
                    throw new ApiException(
                            HttpStatus.FORBIDDEN,
                            "Stylists can only start or complete assigned services.");
                }
            }

            Instant now = Instant.now();
            booking.setStaffStatus(nextStatus);
            if ("COMPLETED".equals(nextStatus)) {
                booking.setStatus("COMPLETED");
            } else if ("CANCELLED".equals(nextStatus) || "NO_SHOW".equals(nextStatus)) {
                booking.setStatus("CANCELLED");
            }
            if ("CHECKED_IN".equals(nextStatus) && booking.getCheckedInAt() == null) {
                booking.setCheckedInAt(now);
            }
            if ("IN_SERVICE".equals(nextStatus) && booking.getStartedAt() == null) {
                booking.setStartedAt(now);
            }
            if ("COMPLETED".equals(nextStatus)) {
                booking.setCompletedAt(now);
            }
            Booking saved = bookingRepository.save(booking);

            auditService.write(
                    actor.staffId(),
                    actor.deviceId(),
                    "booking.status_changed",
                    "booking",
                    booking.getId(),
                    Details.of(
                            "from", currentStatus,
                            "to", nextStatus,
                            "note", note),
                    ip,
                    userAgent);

            return new StatusOutcome(toQueueBooking(saved), currentStatus);
        });

        if (outcome != null) {
            QueueBookingDto booking = outcome.booking();
            sseService.broadcast(
                    "queue.updated",
                    Details.of(
                            "bookingId", booking.id(),
                            "date", booking.date(),
                            "from", outcome.fromStatus(),
                            "status", nextStatus,
                            "updatedBy", actor.staffId()));
        }
        return new BookingResponse(outcome.booking());
    }

    public AssignResponse assign(
            String bookingId,
            AssignRequest body,
            StaffContext actor,
            HttpServletRequest request) {

        String staffId = body == null || body.staffId() == null ? "" : body.staffId().trim();
        if (staffId.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "staffId is required.");
        }

        StaffAccount staff = accountRepository.findById(staffId)
                .filter(account -> Boolean.TRUE.equals(account.getActive()))
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "Staff member not found or inactive."));

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "Booking not found."));

        booking.setAssignedStaffId(staffId);
        bookingRepository.save(booking);

        auditService.write(
                actor.staffId(),
                actor.deviceId(),
                "booking.assigned",
                "booking",
                bookingId,
                Details.of("staffId", staffId, "staffName", staff.getName()),
                RequestMeta.clientIp(request),
                RequestMeta.userAgent(request));
        sseService.broadcast(
                "queue.updated",
                Details.of(
                        "bookingId", bookingId,
                        "date", booking.getDate(),
                        "assignedStaffId", staffId,
                        "updatedBy", actor.staffId()));

        return new AssignResponse(
                new AssignedBookingDto(bookingId, staffId, staff.getName()));
    }

    private QueueBookingDto toQueueBooking(Booking booking) {
        BigDecimal price = Money.round(booking.getPriceAmount());
        BigDecimal discount = Money.round(
                discountRepository.sumAmountByBookingId(booking.getId()));
        BigDecimal paid = Money.round(
                paymentRepository.sumAmountByBookingId(booking.getId()));
        BigDecimal total = Money.nonNegative(price.subtract(discount));
        BigDecimal balance = Money.nonNegative(total.subtract(paid));
        String assignedStaffName = booking.getAssignedStaffId() == null
                ? null
                : accountRepository.findById(booking.getAssignedStaffId())
                        .map(StaffAccount::getName)
                        .orElse(null);

        return new QueueBookingDto(
                booking.getId(),
                booking.getCustomerId(),
                booking.getCustomerName(),
                booking.getCustomerEmail(),
                booking.getServiceId() == null ? null : String.valueOf(booking.getServiceId()),
                booking.getServiceName(),
                booking.getStylistName(),
                booking.getDate(),
                booking.getTime(),
                booking.getStaffStatus(),
                booking.getStatus(),
                booking.getAssignedStaffId(),
                assignedStaffName,
                price,
                discount,
                total,
                paid,
                balance,
                booking.getCheckedInAt(),
                booking.getStartedAt(),
                booking.getCompletedAt(),
                booking.getCreatedAt());
    }

    private record StatusOutcome(QueueBookingDto booking, String fromStatus) {
    }
}
