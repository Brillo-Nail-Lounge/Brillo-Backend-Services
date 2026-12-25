package com.brillo.staff.controller;

import com.brillo.staff.dto.AuditResponse;
import com.brillo.staff.dto.AuditWriteRequest;
import com.brillo.staff.exception.ApiException;
import com.brillo.staff.security.CurrentStaff;
import com.brillo.staff.security.Permissions;
import com.brillo.staff.security.RequirePermission;
import com.brillo.staff.security.StaffContext;
import com.brillo.staff.service.AuditService;
import com.brillo.staff.util.RequestMeta;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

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

    /**
     * Records a catalog change made by an owner through catalog-service. The
     * caller's live staff token and catalog:manage permission are verified by
     * the staff auth interceptor.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission(Permissions.CATALOG_MANAGE)
    public Map<String, Object> write(
            @RequestBody(required = false) AuditWriteRequest body,
            HttpServletRequest request) {
        if (body == null
                || body.action() == null
                || body.action().isBlank()
                || body.entityType() == null
                || body.entityType().isBlank()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "action and entityType are required.");
        }
        StaffContext context = CurrentStaff.from(request);
        auditService.write(
                context.staffId(),
                context.deviceId(),
                body.action().trim(),
                body.entityType().trim(),
                body.entityId(),
                body.details() == null ? Map.of() : body.details(),
                RequestMeta.clientIp(request),
                RequestMeta.userAgent(request));
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("ok", true);
        return response;
    }
}
