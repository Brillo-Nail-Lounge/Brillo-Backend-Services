package com.brillo.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Short-lived, single-use handoff created when Apple's web callback posts an
 * identity token back to the backend for a non-Apple platform (Android).
 * The client redeems the code together with the raw nonce it generated.
 */
@Entity
@Table(name = "oauth_handoffs")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OAuthHandoff {

    @Id
    private String code;

    @Column(nullable = false, length = 32)
    private String provider;

    @Column(name = "id_token", nullable = false, length = 4096)
    private String idToken;

    @Column(length = 255)
    private String name;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
}
