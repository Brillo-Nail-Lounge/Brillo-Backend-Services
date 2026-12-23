package com.brillo.auth.dto;

import com.brillo.auth.entity.PointHistory;

public record PointHistoryDto(String id, String label, int points) {

    public static PointHistoryDto from(PointHistory entry) {
        return new PointHistoryDto(entry.getId(), entry.getLabel(), entry.getPoints());
    }
}
