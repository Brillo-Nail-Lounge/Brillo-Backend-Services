package com.brillo.staff.controller;

import com.brillo.staff.dto.AuditResponse;
import com.brillo.staff.security.Permissions;
import com.brillo.staff.security.RequirePermission;
import com.brillo.staff.service.AuditService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/staff/audit")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    @RequirePermission(Permissions.AUDIT_READ)
    public AuditResponse audit(
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String staffId,
            @RequestParam(required = false) String deviceId,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String entityId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String limit) {
        return new AuditResponse(auditService.query(
                action, staffId, deviceId, entityType, entityId, from, to, limit));
    }
}
