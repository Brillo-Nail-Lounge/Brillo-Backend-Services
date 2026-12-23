package com.brillo.staff.dto;

import java.util.List;

public record AuditResponse(List<AuditEntryDto> entries) {
}
