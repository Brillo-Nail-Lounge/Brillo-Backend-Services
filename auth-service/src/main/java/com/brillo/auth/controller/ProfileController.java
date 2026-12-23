package com.brillo.auth.controller;

import com.brillo.auth.dto.LoyaltyResponse;
import com.brillo.auth.dto.ProfileResponse;
import com.brillo.auth.dto.ProfileUserDto;
import com.brillo.auth.entity.Perk;
import com.brillo.auth.entity.PointHistory;
import com.brillo.auth.entity.User;
import com.brillo.auth.repository.PerkRepository;
import com.brillo.auth.repository.PointHistoryRepository;
import com.brillo.auth.security.CurrentUser;
import com.brillo.auth.service.AuthService;
import com.brillo.auth.service.LoyaltyService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class ProfileController {

    private final AuthService authService;
    private final LoyaltyService loyaltyService;
    private final PerkRepository perkRepository;
    private final PointHistoryRepository pointHistoryRepository;

    public ProfileController(
            AuthService authService,
            LoyaltyService loyaltyService,
            PerkRepository perkRepository,
            PointHistoryRepository pointHistoryRepository) {
        this.authService = authService;
        this.loyaltyService = loyaltyService;
        this.perkRepository = perkRepository;
        this.pointHistoryRepository = pointHistoryRepository;
    }

    @GetMapping("/api/profile")
    public ProfileResponse profile(Authentication authentication) {
        User user = authService.requireUser(CurrentUser.userId(authentication));
        return new ProfileResponse(ProfileUserDto.from(user));
    }

    @GetMapping("/api/loyalty")
    public LoyaltyResponse loyalty(Authentication authentication) {
        User user = authService.requireUser(CurrentUser.userId(authentication));
        List<Perk> perks = perkRepository.findAllByOrderBySortOrderAscIdAsc();
        List<PointHistory> history =
                pointHistoryRepository.findByUserIdOrderByCreatedAtDescIdDesc(user.getId());
        return loyaltyService.build(user, perks, history);
    }
}
