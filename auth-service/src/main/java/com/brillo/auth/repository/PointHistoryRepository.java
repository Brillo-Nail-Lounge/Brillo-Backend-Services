package com.brillo.auth.repository;

import com.brillo.auth.entity.PointHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PointHistoryRepository extends JpaRepository<PointHistory, String> {

    List<PointHistory> findByUserIdOrderByCreatedAtDescIdDesc(String userId);

    void deleteByUserId(String userId);
}
