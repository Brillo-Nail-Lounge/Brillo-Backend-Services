package com.brillo.auth.repository;

import com.brillo.auth.entity.OAuthAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OAuthAccountRepository extends JpaRepository<OAuthAccount, String> {

    Optional<OAuthAccount> findByProviderAndSubject(String provider, String subject);

    List<OAuthAccount> findByUserId(String userId);

    void deleteByUserId(String userId);
}
