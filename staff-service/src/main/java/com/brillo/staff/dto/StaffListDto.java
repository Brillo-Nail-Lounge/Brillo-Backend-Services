package com.brillo.staff.dto;

import com.brillo.staff.entity.StaffAccount;

import java.time.Instant;

public record StaffListDto(
        String id,
        String name,
        String email,
        String role,
        Boolean isActive,
        Instant lastLoginAt,
        boolean hasPin,
        Instant createdAt) {

    public static StaffListDto from(StaffAccount account, boolean hasPin) {
        return new StaffListDto(
                account.getId(),
                account.getName(),
                account.getEmail(),
                account.getRole(),
                account.getActive(),
                account.getLastLoginAt(),
                hasPin,
                account.getCreatedAt());
    }
}
