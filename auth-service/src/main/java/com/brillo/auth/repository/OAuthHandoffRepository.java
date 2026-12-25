package com.brillo.auth.repository;

import com.brillo.auth.entity.OAuthHandoff;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.time.Instant;
import java.util.Optional;

public interface OAuthHandoffRepository extends JpaRepository<OAuthHandoff, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<OAuthHandoff> findByCode(String code);

    void deleteByExpiresAtBefore(Instant cutoff);
}
