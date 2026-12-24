package com.brillo.staff.controller;

import com.brillo.staff.dto.CreateStaffAccountRequest;
import com.brillo.staff.dto.SetPinRequest;
import com.brillo.staff.dto.StaffDto;
import com.brillo.staff.dto.StaffListDto;
import com.brillo.staff.dto.UpdateStaffAccountRequest;
import com.brillo.staff.security.CurrentStaff;
import com.brillo.staff.security.Permissions;
import com.brillo.staff.security.RequirePermission;
import com.brillo.staff.service.StaffAccountService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/staff/accounts")
public class StaffAccountController {

    private final StaffAccountService accountService;

    public StaffAccountController(StaffAccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    @RequirePermission(Permissions.STAFF_MANAGE)
    public Map<String, Object> listAccounts() {
        List<StaffListDto> accounts = accountService.listAccounts();
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("accounts", accounts);
        return response;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission(Permissions.STAFF_MANAGE)
    public Map<String, Object> createAccount(
            @RequestBody(required = false) CreateStaffAccountRequest body,
            HttpServletRequest request) {
        StaffDto staff = accountService.createAccount(
                body, CurrentStaff.from(request), request);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("staff", staff);
        return response;
    }

    @PatchMapping("/{id}")
    @RequirePermission(Permissions.STAFF_MANAGE)
    public Map<String, Object> updateAccount(
            @PathVariable String id,
            @RequestBody(required = false) UpdateStaffAccountRequest body,
            HttpServletRequest request) {
        StaffDto staff = accountService.updateAccount(
                id, body, CurrentStaff.from(request), request);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("staff", staff);
        return response;
    }

    @PutMapping("/{id}/pin")
    public Map<String, Object> setPin(
            @PathVariable String id,
            @RequestBody(required = false) SetPinRequest body,
            HttpServletRequest request) {
        return accountService.setPin(
                id, body, CurrentStaff.from(request), request);
    }

    @DeleteMapping("/{id}/pin")
    public Map<String, Object> revokePin(
            @PathVariable String id,
            HttpServletRequest request) {
        return accountService.revokePin(
                id, CurrentStaff.from(request), request);
    }
}
