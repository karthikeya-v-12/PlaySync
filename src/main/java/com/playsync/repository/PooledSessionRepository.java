package com.playsync.repository;

import com.playsync.entity.PooledSession;
import com.playsync.entity.PooledSessionStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PooledSessionRepository extends JpaRepository<PooledSession, Long> {

    List<PooledSession> findByResourceIdAndStatusAndStartTimeAfterOrderByStartTimeAsc(
            Long resourceId,
            PooledSessionStatus status,
            Instant after);

    List<PooledSession> findByResourceIdAndStartTimeGreaterThanEqualAndStartTimeLessThanOrderByStartTimeAsc(
            Long resourceId,
            Instant from,
            Instant to);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ps FROM PooledSession ps WHERE ps.id = :id")
    Optional<PooledSession> findByIdForUpdate(@Param("id") Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE PooledSession ps
            SET ps.bookedSpots = ps.bookedSpots + :spots
            WHERE ps.id = :id
              AND ps.status = com.playsync.entity.PooledSessionStatus.OPEN
              AND ps.bookedSpots + :spots <= ps.maxCapacity
            """)
    int reserveSpotsAtomically(@Param("id") Long id, @Param("spots") int spots);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE PooledSession ps
            SET ps.bookedSpots = ps.bookedSpots - :spots
            WHERE ps.id = :id
              AND ps.bookedSpots >= :spots
            """)
    int releaseSpotsAtomically(@Param("id") Long id, @Param("spots") int spots);
}
