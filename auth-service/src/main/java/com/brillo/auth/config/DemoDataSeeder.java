package com.brillo.auth.config;

import com.brillo.auth.entity.Perk;
import com.brillo.auth.entity.PointHistory;
import com.brillo.auth.entity.User;
import com.brillo.auth.repository.PerkRepository;
import com.brillo.auth.repository.PointHistoryRepository;
import com.brillo.auth.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Seeds the demo customer used by the Android/iOS apps so a fresh local
 * database behaves exactly like the previous dev backend.
 */
@Configuration
public class DemoDataSeeder {

    private static final List<String> PERKS = List.of(
            "Exclusive event invites",
            "Birthday treat",
            "Early access to new colors",
            "Double points on Tuesdays");

    @Bean
    CommandLineRunner seedDemoData(
            UserRepository userRepository,
            PointHistoryRepository pointHistoryRepository,
            PerkRepository perkRepository,
            PasswordEncoder passwordEncoder,
            @Value("${brillo.demo-data.enabled:true}") boolean enabled) {
        return args -> {
            if (!enabled) {
                return;
            }

            if (perkRepository.count() == 0) {
                for (int i = 0; i < PERKS.size(); i++) {
                    perkRepository.save(Perk.builder()
                            .text(PERKS.get(i))
                            .sortOrder(i)
                            .build());
                }
            }

            if (userRepository.findByEmailIgnoreCase("anna@example.com").isPresent()) {
                return;
            }

            User anna = userRepository.save(User.builder()
                    .id("usr_demo_anna")
                    .name("Anna")
                    .email("anna@example.com")
                    .passwordHash(passwordEncoder.encode("demo1234"))
                    .loyaltyPoints(1250)
                    .referralCode("ANNA250")
                    .createdAt(Instant.parse("2025-01-15T10:00:00Z"))
                    .build());

            Instant now = Instant.now();
            pointHistoryRepository.saveAll(List.of(
                    pointHistory("pts_001", anna.getId(), "Gel Manicure", 250,
                            now.minus(25, ChronoUnit.DAYS)),
                    pointHistory("pts_002", anna.getId(), "Pedicure", 200,
                            now.minus(20, ChronoUnit.DAYS)),
                    pointHistory("pts_003", anna.getId(), "Nail Art", 150,
                            now.minus(15, ChronoUnit.DAYS)),
                    pointHistory("pts_004", anna.getId(), "Birthday treat", 150,
                            now.minus(10, ChronoUnit.DAYS)),
                    pointHistory("pts_005", anna.getId(), "New client bonus", 500,
                            now.minus(5, ChronoUnit.DAYS))));
        };
    }

    private static PointHistory pointHistory(
            String id, String userId, String label, int points, Instant createdAt) {
        return PointHistory.builder()
                .id(id)
                .userId(userId)
                .label(label)
                .points(points)
                .createdAt(createdAt)
                .build();
    }
}
