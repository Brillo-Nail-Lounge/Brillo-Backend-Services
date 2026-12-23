package com.brillo.staff.repository;

import com.brillo.staff.entity.StaffAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StaffAccountRepository extends JpaRepository<StaffAccount, String> {

    Optional<StaffAccount> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<StaffAccount> findAllByOrderByCreatedAtAscIdAsc();

    List<StaffAccount> findByActiveTrueOrderByNameAsc();
}
