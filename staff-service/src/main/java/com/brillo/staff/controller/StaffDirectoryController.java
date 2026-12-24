package com.brillo.staff.controller;

import com.brillo.staff.dto.StaffDirectoryEntryDto;
import com.brillo.staff.security.Permissions;
import com.brillo.staff.security.RequirePermission;
import com.brillo.staff.service.StaffAccountService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only active-staff directory for the stylist assignment picker. Any
 * signed-in staff member with queue access can read it; full account
 * management stays behind {@code staff:manage}.
 */
@RestController
@RequestMapping("/api/staff")
public class StaffDirectoryController {

    private final StaffAccountService accountService;

    public StaffDirectoryController(StaffAccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/directory")
    @RequirePermission(Permissions.QUEUE_READ)
    public Map<String, Object> directory() {
        List<StaffDirectoryEntryDto> staff = accountService.listDirectory();
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("staff", staff);
        return response;
    }
}
