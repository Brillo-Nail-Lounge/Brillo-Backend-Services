package com.brillo.staff.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "staff_pins")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaffPin {

    @Id
    private String id;

    @Column(name = "staff_account_id", nullable = false)
    private String staffAccountId;

    @Column(name = "pin_hash", nullable = false)
    private String pinHash;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "is_revoked")
    @Builder.Default
    private Boolean revoked = false;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "revoked_by")
    private String revokedBy;
}
