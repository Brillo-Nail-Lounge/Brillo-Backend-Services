package com.brillo.staff.dto;

import java.util.List;

public record DeviceStaffResponse(DeviceSummary device, List<DeviceStaffMember> staff) {
}
