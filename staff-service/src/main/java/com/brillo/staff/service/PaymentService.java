package com.brillo.staff.service;

import com.brillo.staff.dto.BookingBalanceDto;
import com.brillo.staff.dto.CreatedDiscountDto;
import com.brillo.staff.dto.DiscountCreateResponse;
import com.brillo.staff.dto.DiscountRequest;
import com.brillo.staff.dto.PaymentCreateResponse;
import com.brillo.staff.dto.PaymentDto;
import com.brillo.staff.dto.PaymentListResponse;
import com.brillo.staff.dto.PaymentRequest;
import com.brillo.staff.dto.PaymentStatusDto;
import com.brillo.staff.dto.RefundCreateResponse;
import com.brillo.staff.dto.RefundDto;
import com.brillo.staff.dto.RefundListResponse;
import com.brillo.staff.dto.RefundRequest;
import com.brillo.staff.entity.Booking;
import com.brillo.staff.entity.BookingDiscount;
import com.brillo.staff.entity.Payment;
import com.brillo.staff.entity.Refund;
import com.brillo.staff.exception.ApiException;
import com.brillo.staff.payment.PaymentProvider;
import com.brillo.staff.repository.BookingDiscountRepository;
import com.brillo.staff.repository.BookingRepository;
import com.brillo.staff.repository.PaymentRepository;
import com.brillo.staff.repository.RefundRepository;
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
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class PaymentService {

    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final BookingDiscountRepository discountRepository;
    private final PaymentProvider paymentProvider;
    private final AuditService auditService;
    private final SseService sseService;
    private final TransactionTemplate transactionTemplate;

    public PaymentService(
            BookingRepository bookingRepository,
            PaymentRepository paymentRepository,
            RefundRepository refundRepository,
            BookingDiscountRepository discountRepository,
            PaymentProvider paymentProvider,
            AuditService auditService,
            SseService sseService,
            PlatformTransactionManager transactionManager) {
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.discountRepository = discountRepository;
        this.paymentProvider = paymentProvider;
        this.auditService = auditService;
        this.sseService = sseService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public PaymentCreateResponse recordPayment(
            String bookingId,
            PaymentRequest body,
            StaffContext actor,
            HttpServletRequest request) {

        BigDecimal amount = Money.round(body == null ? null : body.amount());
        String mode = body == null || body.mode() == null
                ? ""
                : body.mode().trim().toUpperCase(Locale.ROOT);
        String rawReference = body == null ? null : body.reference();
        String reference;
        if (rawReference == null || rawReference.isEmpty()) {
            reference = null;
        } else {
            String trimmed = rawReference.trim();
            reference = trimmed.length() > 120 ? trimmed.substring(0, 120) : trimmed;
        }

        if (amount.signum() <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "amount must be greater than 0.");
        }
        if (!paymentProvider.supportedModes().contains(mode)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "mode must be one of: " + String.join(", ", paymentProvider.supportedModes()) + ".");
        }

        String ip = RequestMeta.clientIp(request);
        String userAgent = RequestMeta.userAgent(request);

        PaymentCreateResponse response = transactionTemplate.execute(status -> {
            Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.NOT_FOUND, "Booking not found."));
            if ("CANCELLED".equals(booking.getStaffStatus())) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "Cannot record a payment for a cancelled booking.");
            }

            BigDecimal price = Money.round(booking.getPriceAmount());
            BigDecimal discount = Money.round(
                    discountRepository.sumAmountByBookingId(bookingId));
            BigDecimal total = Money.nonNegative(price.subtract(discount));
            BigDecimal paid = Money.round(
                    paymentRepository.sumAmountByBookingId(bookingId));
            BigDecimal balance = Money.nonNegative(total.subtract(paid));
            if (amount.compareTo(balance.add(Money.TOLERANCE)) > 0) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "Payment exceeds the remaining balance.",
                        Details.of("balance", balance));
            }

            Instant now = Instant.now();
            Payment payment = Payment.builder()
                    .id("pay_" + UUID.randomUUID())
                    .bookingId(booking.getId())
                    .amount(amount)
                    .mode(mode)
                    .reference(reference)
                    .status("RECORDED")
                    .recordedBy(actor.staffId())
                    .deviceId(actor.deviceId())
                    .createdAt(now)
                    .build();
            Payment saved = paymentProvider.recordPayment(payment);

            auditService.write(
                    actor.staffId(),
                    actor.deviceId(),
                    "payment.recorded",
                    "payment",
                    saved.getId(),
                    Details.of(
                            "bookingId", booking.getId(),
                            "amount", amount,
                            "mode", mode,
                            "reference", reference),
                    ip,
                    userAgent);

            BigDecimal newPaid = Money.round(paid.add(amount));
            BigDecimal newBalance = Money.nonNegative(balance.subtract(amount));
            return new PaymentCreateResponse(
                    PaymentDto.from(saved, Money.ZERO),
                    new BookingBalanceDto(booking.getId(), total, newPaid, newBalance));
        });

        if (response != null) {
            sseService.broadcast(
                    "payment.recorded",
                    Details.of(
                            "bookingId", bookingId,
                            "paymentId", response.payment().id(),
                            "amount", response.payment().amount(),
                            "mode", mode,
                            "recordedBy", actor.staffId()));
        }
        return response;
    }

    public PaymentListResponse listPayments(String bookingId) {
        List<PaymentDto> payments = paymentRepository
                .findByBookingIdOrderByCreatedAtAscIdAsc(bookingId)
                .stream()
                .map(payment -> PaymentDto.from(
                        payment,
                        refundRepository.sumAmountByPaymentId(payment.getId())))
                .toList();
        return new PaymentListResponse(payments);
    }

    public DiscountCreateResponse applyDiscount(
            String bookingId,
            DiscountRequest body,
            StaffContext actor,
            HttpServletRequest request) {

        BigDecimal amount = Money.round(body == null ? null : body.amount());
        String rawReason = body == null || body.reason() == null ? "" : body.reason().trim();
        String reason = rawReason.length() > 200 ? rawReason.substring(0, 200) : rawReason;

        if (amount.signum() <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "amount must be greater than 0.");
        }
        if (reason.isEmpty()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "reason is required for a discount.");
        }

        String ip = RequestMeta.clientIp(request);
        String userAgent = RequestMeta.userAgent(request);

        CreatedDiscountDto discount = transactionTemplate.execute(status -> {
            Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.NOT_FOUND, "Booking not found."));
            if ("CANCELLED".equals(booking.getStaffStatus())) {
                throw new ApiException(
                        HttpStatus.CONFLICT, "Cannot discount a cancelled booking.");
            }

            BigDecimal price = Money.round(booking.getPriceAmount());
            BigDecimal existingDiscount = Money.round(
                    discountRepository.sumAmountByBookingId(bookingId));
            if (existingDiscount.add(amount).compareTo(price.add(Money.TOLERANCE)) > 0) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "Discount cannot exceed the service price.",
                        Details.of(
                                "remainingDiscount",
                                Money.nonNegative(price.subtract(existingDiscount))));
            }

            Instant now = Instant.now();
            BookingDiscount entity = BookingDiscount.builder()
                    .id("dsc_" + UUID.randomUUID())
                    .bookingId(booking.getId())
                    .amount(amount)
                    .reason(reason)
                    .appliedBy(actor.staffId())
                    .deviceId(actor.deviceId())
                    .createdAt(now)
                    .build();
            BookingDiscount saved = discountRepository.save(entity);

            auditService.write(
                    actor.staffId(),
                    actor.deviceId(),
                    "discount.applied",
                    "booking",
                    booking.getId(),
                    Details.of(
                            "discountId", saved.getId(),
                            "amount", amount,
                            "reason", reason),
                    ip,
                    userAgent);

            return new CreatedDiscountDto(
                    saved.getId(),
                    saved.getBookingId(),
                    Money.round(saved.getAmount()),
                    saved.getReason(),
                    saved.getAppliedBy(),
                    saved.getCreatedAt());
        });

        if (discount != null) {
            sseService.broadcast(
                    "queue.updated",
                    Details.of(
                            "bookingId", bookingId,
                            "discountId", discount.id(),
                            "updatedBy", actor.staffId()));
        }
        return new DiscountCreateResponse(discount);
    }

    public RefundCreateResponse recordRefund(
            String paymentId,
            RefundRequest body,
            StaffContext actor,
            HttpServletRequest request) {

        BigDecimal amount = Money.round(body == null ? null : body.amount());
        String rawReason = body == null || body.reason() == null ? "" : body.reason().trim();
        String reason = rawReason.length() > 200 ? rawReason.substring(0, 200) : rawReason;

        if (amount.signum() <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "amount must be greater than 0.");
        }
        if (reason.isEmpty()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "reason is required for a refund.");
        }

        String ip = RequestMeta.clientIp(request);
        String userAgent = RequestMeta.userAgent(request);

        RefundOutcome outcome = transactionTemplate.execute(status -> {
            Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.NOT_FOUND, "Payment not found."));

            BigDecimal refunded = Money.round(
                    refundRepository.sumAmountByPaymentId(paymentId));
            BigDecimal remaining = Money.round(payment.getAmount().subtract(refunded));
            if (amount.compareTo(remaining.add(Money.TOLERANCE)) > 0) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "Refund exceeds the refundable amount.",
                        Details.of("refundable", remaining));
            }

            Instant now = Instant.now();
            Refund refund = Refund.builder()
                    .id("ref_" + UUID.randomUUID())
                    .paymentId(payment.getId())
                    .amount(amount)
                    .reason(reason)
                    .status("COMPLETED")
                    .requestedBy(actor.staffId())
                    .approvedBy(actor.staffId())
                    .deviceId(actor.deviceId())
                    .createdAt(now)
                    .build();
            Refund saved = paymentProvider.recordRefund(refund);

            BigDecimal totalRefunded = Money.round(refunded.add(amount));
            String paymentStatus = totalRefunded.compareTo(Money.round(payment.getAmount())) >= 0
                    ? "REFUNDED"
                    : "PARTIALLY_REFUNDED";
            payment.setStatus(paymentStatus);
            paymentRepository.save(payment);

            auditService.write(
                    actor.staffId(),
                    actor.deviceId(),
                    "refund.created",
                    "refund",
                    saved.getId(),
                    Details.of(
                            "paymentId", payment.getId(),
                            "bookingId", payment.getBookingId(),
                            "amount", amount,
                            "reason", reason),
                    ip,
                    userAgent);

            return new RefundOutcome(
                    new RefundCreateResponse(
                            RefundDto.from(saved),
                            new PaymentStatusDto(payment.getId(), paymentStatus)),
                    payment.getBookingId());
        });

        if (outcome != null) {
            sseService.broadcast(
                    "payment.refunded",
                    Details.of(
                            "paymentId", paymentId,
                            "bookingId", outcome.bookingId(),
                            "refundId", outcome.response().refund().id(),
                            "amount", amount,
                            "by", actor.staffId()));
        }
        return outcome.response();
    }

    public RefundListResponse listRefunds(String paymentId) {
        List<RefundDto> refunds = refundRepository
                .findByPaymentIdOrderByCreatedAtAscIdAsc(paymentId)
                .stream()
                .map(RefundDto::from)
                .toList();
        return new RefundListResponse(refunds);
    }

    private record RefundOutcome(RefundCreateResponse response, String bookingId) {
    }
}
