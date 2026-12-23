package com.brillo.booking.controller;

import com.brillo.booking.dto.TreatmentsResponse;
import com.brillo.booking.security.CurrentCustomer;
import com.brillo.booking.service.TreatmentService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/treatments")
public class TreatmentController {

    private final TreatmentService treatmentService;

    public TreatmentController(TreatmentService treatmentService) {
        this.treatmentService = treatmentService;
    }

    @GetMapping
    public TreatmentsResponse list(HttpServletRequest request) {
        String userId = CurrentCustomer.from(request).userId();
        return new TreatmentsResponse(treatmentService.list(userId));
    }
}
