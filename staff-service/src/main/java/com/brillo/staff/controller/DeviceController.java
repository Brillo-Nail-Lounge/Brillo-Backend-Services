package com.brillo.staff.controller;

import com.brillo.staff.dto.ActivateDeviceRequest;
import com.brillo.staff.dto.ActivationResponse;
import com.brillo.staff.dto.DeviceDto;
import com.brillo.staff.dto.DeviceSecretRequest;
import com.brillo.staff.dto.DeviceStaffResponse;
import com.brillo.staff.dto.EnrollDeviceRequest;
import com.brillo.staff.dto.EnrollmentResponse;
import com.brillo.staff.security.CurrentStaff;
import com.brillo.staff.security.Permissions;
import com.brillo.staff.security.RequirePermission;
import com.brillo.staff.service.DeviceService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/staff/devices")
public class DeviceController {

    private final DeviceService deviceService;

    public DeviceController(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @PostMapping("/enroll")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission(Permissions.DEVICE_MANAGE)
    public EnrollmentResponse enroll(
            @RequestBody(required = false) EnrollDeviceRequest body,
            HttpServletRequest request) {
        return deviceService.enroll(body, CurrentStaff.from(request), request);
    }

    @PostMapping("/activate")
    public ActivationResponse activate(
            @RequestBody(required = false) ActivateDeviceRequest body,
            HttpServletRequest request) {
        return deviceService.activate(body, request);
    }

    @PostMapping("/{id}/staff")
    public DeviceStaffResponse staffForDevice(
            @PathVariable String id,
            @RequestBody(required = false) DeviceSecretRequest body,
            HttpServletRequest request) {
        return deviceService.staffForDevice(id, body, request);
    }

    @GetMapping
    @RequirePermission(Permissions.DEVICE_MANAGE)
    public Map<String, Object> listDevices() {
        List<DeviceDto> devices = deviceService.listDevices();
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("devices", devices);
        return response;
    }

    @PostMapping("/{id}/revoke")
    @RequirePermission(Permissions.DEVICE_MANAGE)
    public Map<String, Object> revokeDevice(
            @PathVariable String id,
            HttpServletRequest request) {
        return deviceService.revokeDevice(id, CurrentStaff.from(request), request);
    }
}
