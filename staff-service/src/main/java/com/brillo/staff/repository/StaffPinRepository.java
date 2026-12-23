package com.brillo.staff.repository;

import com.brillo.staff.entity.StaffPin;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface StaffPinRepository extends JpaRepository<StaffPin, String> {

    @Query("""
            select p from StaffPin p
            where p.staffAccountId = :staffId
              and p.revoked = false
              and (p.expiresAt is null or p.expiresAt > :now)
            order by p.createdAt desc
            """)
    List<StaffPin> findActivePins(@Param("staffId") String staffId, @Param("now") Instant now);

    @Query("""
            select count(p) > 0 from StaffPin p
            where p.staffAccountId = :staffId
              and p.revoked = false
              and (p.expiresAt is null or p.expiresAt > :now)
            """)
    boolean hasActivePin(@Param("staffId") String staffId, @Param("now") Instant now);

    @Modifying(flushAutomatically = true)
    @Query("""
            update StaffPin p
            set p.revoked = true, p.revokedAt = :now, p.revokedBy = :revokedBy
            where p.staffAccountId = :staffId and p.revoked = false
            """)
    int revokeActivePins(
            @Param("staffId") String staffId,
            @Param("revokedBy") String revokedBy,
            @Param("now") Instant now);
}
