package com.brillo.auth.repository;

import com.brillo.auth.entity.Perk;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PerkRepository extends JpaRepository<Perk, Long> {

    List<Perk> findAllByOrderBySortOrderAscIdAsc();
}
