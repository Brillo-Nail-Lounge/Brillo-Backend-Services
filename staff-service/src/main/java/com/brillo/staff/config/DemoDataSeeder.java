package com.brillo.staff.config;

import com.brillo.staff.entity.StaffAccount;
import com.brillo.staff.entity.StaffPin;
import com.brillo.staff.repository.StaffAccountRepository;
import com.brillo.staff.repository.StaffPinRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Instant;
import java.util.List;

/**
 * Seeds the demo staff accounts and default PIN on an empty database so the
 * tablet apps can be unlocked immediately after a fresh start.
 */
@Configuration
public class DemoDataSeeder {

    private static final String DEMO_PIN = "1234";

    private record DemoStaff(String id, String name, String email, String password, String role) {
    }

    private static final List<DemoStaff> DEMO_STAFF = List.of(
            new DemoStaff("stf_admin", "Brillo Admin", "admin@brillo.com", "admin1234", "OWNER"),
            new DemoStaff("stf_manager", "Maya Manager", "manager@brillo.com", "brillo1234", "MANAGER"),
            new DemoStaff("stf_frontdesk", "Farah Front Desk", "frontdesk@brillo.com", "brillo1234", "FRONT_DESK"),
            new DemoStaff("stf_stylist", "Sana Stylist", "stylist@brillo.com", "brillo1234", "STYLIST"));

    @Bean
    CommandLineRunner seedDemoStaff(
            StaffAccountRepository accountRepository,
            StaffPinRepository pinRepository,
            BCryptPasswordEncoder passwordEncoder,
            @Value("${brillo.demo-data.enabled:true}") boolean enabled) {
        return args -> {
            if (!enabled) {
                return;
            }

            if (accountRepository.count() == 0) {
                Instant now = Instant.now();
                for (DemoStaff demo : DEMO_STAFF) {
                    accountRepository.save(StaffAccount.builder()
                            .id(demo.id())
                            .name(demo.name())
                            .email(demo.email())
                            .passwordHash(passwordEncoder.encode(demo.password()))
                            .role(demo.role())
                            .active(true)
                            .createdAt(now)
                            .failedLoginAttempts(0)
                            .build());
                }
            }

            if (pinRepository.count() == 0) {
                Instant now = Instant.now();
                String pinHash = passwordEncoder.encode(DEMO_PIN);
                for (DemoStaff demo : DEMO_STAFF) {
                    if (accountRepository.existsById(demo.id())) {
                        pinRepository.save(StaffPin.builder()
                                .id("pin_" + demo.id())
                                .staffAccountId(demo.id())
                                .pinHash(pinHash)
                                .createdAt(now)
                                .revoked(false)
                                .build());
                    }
                }
            }
        };
    }
}
