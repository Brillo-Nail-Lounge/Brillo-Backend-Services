package com.brillo.staff.dto;

public record PinLoginRequest(String deviceId, String deviceSecret, String staffId, String pin) {
}
