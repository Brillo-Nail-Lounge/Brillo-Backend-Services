package com.brillo.staff.dto;

import com.brillo.staff.entity.StaffAccount;

/**
 * Minimal active-staff entry used by the tablet apps to populate the stylist
 * assignment picker. It intentionally omits email, login and PIN metadata.
 */
public record StaffDirectoryEntryDto(String id, String name, String role) {

    public static StaffDirectoryEntryDto from(StaffAccount account) {
        return new StaffDirectoryEntryDto(
                account.getId(),
                account.getName(),
                account.getRole());
    }
}
