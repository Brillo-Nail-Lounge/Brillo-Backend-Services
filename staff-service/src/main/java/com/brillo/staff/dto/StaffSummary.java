package com.brillo.staff.dto;

import com.brillo.staff.entity.StaffAccount;

public record StaffSummary(String id, String name, String email, String role) {

    public static StaffSummary from(StaffAccount account) {
        return new StaffSummary(
                account.getId(),
                account.getName(),
                account.getEmail(),
                account.getRole());
    }
}
