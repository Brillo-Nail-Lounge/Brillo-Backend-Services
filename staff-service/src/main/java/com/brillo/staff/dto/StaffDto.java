package com.brillo.staff.dto;

import com.brillo.staff.entity.StaffAccount;

import java.time.Instant;

public record StaffDto(
        String id,
        String name,
        String email,
        String role,
        Boolean isActive,
        Instant lastLoginAt) {

    public static StaffDto from(StaffAccount account) {
        return new StaffDto(
                account.getId(),
                account.getName(),
                account.getEmail(),
                account.getRole(),
                account.getActive(),
                account.getLastLoginAt());
    }
}
