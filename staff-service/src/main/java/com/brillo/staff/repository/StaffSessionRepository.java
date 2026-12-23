package com.brillo.staff.repository;

import com.brillo.staff.entity.StaffSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface StaffSessionRepository extends JpaRepository<StaffSession, String> {

    Optional<StaffSession> findByRefreshTokenHash(String refreshTokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from StaffSession s where s.refreshTokenHash = :hash")
    Optional<StaffSession> findByRefreshTokenHashForUpdate(@Param("hash") String hash);

    @Modifying(flushAutomatically = true)
    @Query("""
            update StaffSession s
            set s.revokedAt = :now, s.revokedBy = :revokedBy, s.revokedReason = :reason
            where s.id = :id and s.revokedAt is null
            """)
    int revokeSession(
            @Param("id") String id,
            @Param("revokedBy") String revokedBy,
            @Param("reason") String reason,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true)
    @Query("""
            update StaffSession s
            set s.revokedAt = :now, s.revokedReason = 'TOKEN_REUSE'
            where s.staffAccountId = :staffId and s.revokedAt is null
            """)
    int revokeAllForReuse(@Param("staffId") String staffId, @Param("now") Instant now);

    @Modifying(flushAutomatically = true)
    @Query("""
            update StaffSession s
            set s.revokedAt = :now, s.revokedBy = :revokedBy, s.revokedReason = :reason
            where s.staffAccountId = :staffId and s.revokedAt is null
            """)
    int revokeAllForStaff(
            @Param("staffId") String staffId,
            @Param("revokedBy") String revokedBy,
            @Param("reason") String reason,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true)
    @Query("""
            update StaffSession s
            set s.revokedAt = :now, s.revokedBy = :revokedBy, s.revokedReason = :reason
            where s.deviceId = :deviceId and s.revokedAt is null
            """)
    int revokeAllForDevice(
            @Param("deviceId") String deviceId,
            @Param("revokedBy") String revokedBy,
            @Param("reason") String reason,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true)
    @Query("update StaffSession s set s.lastUsedAt = :now where s.id = :id")
    int touch(@Param("id") String id, @Param("now") Instant now);
}
