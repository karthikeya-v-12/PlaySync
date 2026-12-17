package com.playsync.repository;

import com.playsync.entity.WaitlistEntry;
import com.playsync.entity.WaitlistStatus;
import com.playsync.entity.WaitlistTargetType;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WaitlistEntryRepository extends JpaRepository<WaitlistEntry, Long> {

    List<WaitlistEntry> findByUserIdOrderByCreatedAtDesc(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM WaitlistEntry w WHERE w.id = :id")
    Optional<WaitlistEntry> findByIdForUpdate(@Param("id") Long id);

    @Query(value = """
            SELECT * FROM waitlist_entries
            WHERE target_type = :targetType
              AND target_id = :targetId
              AND status = 'WAITLISTED'
            ORDER BY created_at ASC, id ASC
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<WaitlistEntry> findOldestWaitlistedForUpdateSkipLocked(
            @Param("targetType") String targetType,
            @Param("targetId") Long targetId);

    @Query(value = """
            SELECT * FROM waitlist_entries
            WHERE status = 'OFFERED'
              AND offer_expires_at < :now
            ORDER BY offer_expires_at ASC, id ASC
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<WaitlistEntry> findNextExpiredOfferForUpdateSkipLocked(@Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE WaitlistEntry w
            SET w.status = :newStatus,
                w.resolvedAt = :resolvedAt,
                w.updatedAt = :resolvedAt
            WHERE w.targetType = :targetType
              AND w.targetId = :targetId
              AND w.status IN (
                  com.playsync.entity.WaitlistStatus.WAITLISTED,
                  com.playsync.entity.WaitlistStatus.OFFERED
              )
            """)
    int resolveActiveEntriesForTarget(
            @Param("targetType") WaitlistTargetType targetType,
            @Param("targetId") Long targetId,
            @Param("newStatus") WaitlistStatus newStatus,
            @Param("resolvedAt") Instant resolvedAt);

    long countByTargetTypeAndTargetIdAndStatus(
            WaitlistTargetType targetType,
            Long targetId,
            WaitlistStatus status);
}
