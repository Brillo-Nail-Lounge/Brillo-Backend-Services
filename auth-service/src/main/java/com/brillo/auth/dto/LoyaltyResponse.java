package com.brillo.auth.dto;

import java.util.List;

public record LoyaltyResponse(
        String userName,
        int points,
        String tier,
        String nextTier,
        int nextTierPoints,
        int pointsToNext,
        float progress,
        String nextTierBenefit,
        List<String> perks,
        List<PointHistoryDto> history,
        String referralCode) {
}
