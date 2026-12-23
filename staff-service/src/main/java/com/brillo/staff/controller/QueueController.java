package com.brillo.staff.controller;

import com.brillo.staff.dto.AssignRequest;
import com.brillo.staff.dto.AssignResponse;
import com.brillo.staff.dto.BookingResponse;
import com.brillo.staff.dto.QueueDetailResponse;
import com.brillo.staff.dto.QueueResponse;
import com.brillo.staff.dto.StatusUpdateRequest;
import com.brillo.staff.security.CurrentStaff;
import com.brillo.staff.security.Permissions;
import com.brillo.staff.security.RequirePermission;
import com.brillo.staff.service.QueueService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/staff/queue")
public class QueueController {

    private final QueueService queueService;

    public QueueController(QueueService queueService) {
        this.queueService = queueService;
    }

    @GetMapping
    @RequirePermission(Permissions.QUEUE_READ)
    public QueueResponse queue(@RequestParam(required = false) String date) {
        return queueService.getQueue(date);
    }

    @GetMapping("/{id}")
    @RequirePermission(Permissions.QUEUE_READ)
    public QueueDetailResponse queueDetail(@PathVariable String id) {
        return queueService.getQueueDetail(id);
    }

    @PatchMapping("/{id}/status")
    @RequirePermission(Permissions.QUEUE_WRITE)
    public BookingResponse updateStatus(
            @PathVariable String id,
            @RequestBody(required = false) StatusUpdateRequest body,
            HttpServletRequest request) {
        return queueService.updateStatus(
                id, body, CurrentStaff.from(request), request);
    }

    @PatchMapping("/{id}/assign")
    @RequirePermission(Permissions.QUEUE_ASSIGN)
    public AssignResponse assign(
            @PathVariable String id,
            @RequestBody(required = false) AssignRequest body,
            HttpServletRequest request) {
        return queueService.assign(
                id, body, CurrentStaff.from(request), request);
    }
}
