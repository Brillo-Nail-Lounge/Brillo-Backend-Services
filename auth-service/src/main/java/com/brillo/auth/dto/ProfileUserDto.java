package com.brillo.auth.dto;

import com.brillo.auth.entity.User;

public record ProfileUserDto(
        String id,
        String name,
        String email,
        int points,
        String referralCode,
        String memberSince) {

    public static ProfileUserDto from(User user) {
        int points = user.getLoyaltyPoints() == null ? 0 : user.getLoyaltyPoints();
        return new ProfileUserDto(
                user.getId(),
                user.getName(),
                user.getEmail(),
                points,
                user.getReferralCode(),
                user.getCreatedAt() == null ? null : user.getCreatedAt().toString());
    }
}
