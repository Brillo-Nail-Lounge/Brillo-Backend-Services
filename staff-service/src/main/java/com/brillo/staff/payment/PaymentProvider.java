package com.brillo.staff.payment;

import com.brillo.staff.entity.Payment;
import com.brillo.staff.entity.Refund;

import java.util.List;

/**
 * Records manual payments and refunds. v1 only supports CASH, CARD and UPI
 * recorded directly by staff; a future gateway can implement this interface.
 */
public interface PaymentProvider {

    List<String> supportedModes();

    Payment recordPayment(Payment payment);

    Refund recordRefund(Refund refund);
}
