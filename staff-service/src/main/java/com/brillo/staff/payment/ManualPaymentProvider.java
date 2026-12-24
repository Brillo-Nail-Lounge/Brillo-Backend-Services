package com.brillo.staff.payment;

import com.brillo.staff.entity.Payment;
import com.brillo.staff.entity.Refund;
import com.brillo.staff.repository.PaymentRepository;
import com.brillo.staff.repository.RefundRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class ManualPaymentProvider implements PaymentProvider {

    private static final List<String> SUPPORTED_MODES = List.of("CASH", "CARD", "UPI");

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;

    public ManualPaymentProvider(
            PaymentRepository paymentRepository,
            RefundRepository refundRepository) {
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
    }

    @Override
    public List<String> supportedModes() {
        return SUPPORTED_MODES;
    }

    @Override
    public Payment recordPayment(Payment payment) {
        if (payment.getStatus() == null) {
            payment.setStatus("RECORDED");
        }
        if (payment.getCreatedAt() == null) {
            payment.setCreatedAt(Instant.now());
        }
        return paymentRepository.save(payment);
    }

    @Override
    public Refund recordRefund(Refund refund) {
        if (refund.getStatus() == null) {
            refund.setStatus("COMPLETED");
        }
        if (refund.getCreatedAt() == null) {
            refund.setCreatedAt(Instant.now());
        }
        return refundRepository.save(refund);
    }
}
