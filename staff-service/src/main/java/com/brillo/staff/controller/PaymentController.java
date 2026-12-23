package com.brillo.staff.controller;

import com.brillo.staff.dto.DiscountCreateResponse;
import com.brillo.staff.dto.DiscountRequest;
import com.brillo.staff.dto.PaymentCreateResponse;
import com.brillo.staff.dto.PaymentListResponse;
import com.brillo.staff.dto.PaymentRequest;
import com.brillo.staff.dto.RefundCreateResponse;
import com.brillo.staff.dto.RefundListResponse;
import com.brillo.staff.dto.RefundRequest;
import com.brillo.staff.security.CurrentStaff;
import com.brillo.staff.security.Permissions;
import com.brillo.staff.security.RequirePermission;
import com.brillo.staff.service.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/staff")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/queue/{id}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission(Permissions.PAYMENT_RECORD)
    public PaymentCreateResponse recordPayment(
            @PathVariable String id,
            @RequestBody(required = false) PaymentRequest body,
            HttpServletRequest request) {
        return paymentService.recordPayment(
                id, body, CurrentStaff.from(request), request);
    }

    @GetMapping("/queue/{id}/payments")
    @RequirePermission(Permissions.QUEUE_READ)
    public PaymentListResponse listPayments(@PathVariable String id) {
        return paymentService.listPayments(id);
    }

    @PostMapping("/queue/{id}/discounts")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission(Permissions.DISCOUNT_APPLY)
    public DiscountCreateResponse applyDiscount(
            @PathVariable String id,
            @RequestBody(required = false) DiscountRequest body,
            HttpServletRequest request) {
        return paymentService.applyDiscount(
                id, body, CurrentStaff.from(request), request);
    }

    @PostMapping("/payments/{id}/refunds")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission(Permissions.REFUND_CREATE)
    public RefundCreateResponse recordRefund(
            @PathVariable String id,
            @RequestBody(required = false) RefundRequest body,
            HttpServletRequest request) {
        return paymentService.recordRefund(
                id, body, CurrentStaff.from(request), request);
    }

    @GetMapping("/payments/{id}/refunds")
    @RequirePermission(Permissions.QUEUE_READ)
    public RefundListResponse listRefunds(@PathVariable String id) {
        return paymentService.listRefunds(id);
    }
}
