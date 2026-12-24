package com.brillo.staff.dto;

public record CreateStaffAccountRequest(
        String name,
        String email,
        String password,
        String role,
        String pin) {
}
