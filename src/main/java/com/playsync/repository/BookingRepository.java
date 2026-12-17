package com.playsync.repository;

import com.playsync.entity.Booking;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @Query("""
            SELECT b FROM Booking b
            JOIN FETCH b.resource r
            JOIN FETCH b.user u
            WHERE b.user.id = :userId
            ORDER BY b.createdAt DESC
            """)
    List<Booking> findByUserIdWithDetails(@Param("userId") Long userId);

    @Query("""
            SELECT b FROM Booking b
            JOIN FETCH b.resource r
            JOIN FETCH b.user u
            LEFT JOIN FETCH b.pooledSession ps
            WHERE b.id = :id
            """)
    Optional<Booking> findByIdWithDetails(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Booking b WHERE b.id = :id")
    Optional<Booking> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT b FROM Booking b
            WHERE b.resource.id = :resourceId
              AND b.status IN (
                  com.playsync.entity.BookingStatus.HELD,
                  com.playsync.entity.BookingStatus.LOBBY_OPEN,
                  com.playsync.entity.BookingStatus.CONFIRMED
              )
              AND b.bufferEndTime > :dayStart
              AND b.startTime < :dayEnd
            ORDER BY b.startTime ASC
            """)
    List<Booking> findActiveBookingsInWindow(
            @Param("resourceId") Long resourceId,
            @Param("dayStart") Instant dayStart,
            @Param("dayEnd") Instant dayEnd);

    @Query("""
            SELECT b FROM Booking b
            WHERE b.status = com.playsync.entity.BookingStatus.HELD
              AND b.holdExpiresAt IS NOT NULL
              AND b.holdExpiresAt < :now
            ORDER BY b.holdExpiresAt ASC
            """)
    List<Booking> findExpiredHeldBookings(@Param("now") Instant now);
}
