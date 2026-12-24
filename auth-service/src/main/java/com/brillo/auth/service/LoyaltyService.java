package com.brillo.auth.service;

import com.brillo.auth.dto.LoyaltyResponse;
import com.brillo.auth.dto.PointHistoryDto;
import com.brillo.auth.entity.Perk;
import com.brillo.auth.entity.PointHistory;
import com.brillo.auth.entity.User;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class LoyaltyService {

    private static final List<Tier> TIERS = List.of(
            new Tier("Member", 0, "Member unlocks birthday treats"),
            new Tier("Silver", 500, "Silver unlocks priority booking"),
            new Tier("Gold", 1000, "Gold unlocks 10% off services"),
            new Tier("Diamond", 2000, "Diamond unlocks 15% off"));

    public LoyaltyResponse build(User user, List<Perk> perks, List<PointHistory> history) {
        int points = user.getLoyaltyPoints() == null ? 0 : user.getLoyaltyPoints();
        TierState tier = tierFor(points);

        return new LoyaltyResponse(
                user.getName(),
                points,
                tier.tier(),
                tier.nextTier(),
                tier.nextTierPoints(),
                tier.pointsToNext(),
                tier.progress(),
                tier.nextTierBenefit(),
                perks.stream().map(Perk::getText).toList(),
                history.stream().map(PointHistoryDto::from).toList(),
                user.getReferralCode());
    }

    static TierState tierFor(int points) {
        Tier current = TIERS.get(0);
        Tier next = TIERS.get(1);

        for (int i = 0; i < TIERS.size(); i++) {
            if (points >= TIERS.get(i).minPoints()) {
                current = TIERS.get(i);
                next = i + 1 < TIERS.size() ? TIERS.get(i + 1) : null;
            }
        }

        if (next == null) {
            return new TierState(
                    current.name(),
                    current.name(),
                    current.minPoints(),
                    0,
                    1.0f,
                    current.benefit());
        }

        int span = next.minPoints() - current.minPoints();
        int earnedInTier = points - current.minPoints();
        float progress = span <= 0 ? 1.0f : (float) earnedInTier / span;
        progress = Math.max(0f, Math.min(1f, progress));

        return new TierState(
                current.name(),
                next.name(),
                next.minPoints(),
                Math.max(next.minPoints() - points, 0),
                progress,
                next.benefit());
    }

    private record Tier(String name, int minPoints, String benefit) {
    }

    record TierState(
            String tier,
            String nextTier,
            int nextTierPoints,
            int pointsToNext,
            float progress,
            String nextTierBenefit) {
    }
}
