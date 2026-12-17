package com.playsync.repository;

import com.playsync.entity.Lobby;
import com.playsync.entity.LobbyStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LobbyRepository extends JpaRepository<Lobby, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM Lobby l WHERE l.id = :id")
    Optional<Lobby> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT l FROM Lobby l
            JOIN FETCH l.booking b
            JOIN FETCH l.resource r
            JOIN FETCH l.venue v
            JOIN FETCH l.hostUser h
            WHERE l.id = :id
            """)
    Optional<Lobby> findByIdWithDetails(@Param("id") Long id);

    Optional<Lobby> findByBookingId(Long bookingId);

    boolean existsByBookingId(Long bookingId);

    boolean existsByInviteCode(String inviteCode);

    List<Lobby> findByStatusAndHoldExpiresAtBefore(LobbyStatus status, Instant now);

    @Query(value = """
            SELECT l.*
            FROM lobbies l
            WHERE l.is_public = TRUE
              AND l.status IN ('OPEN', 'CONFIRMED')
              AND l.start_time > :now
              AND (CAST(:sport AS VARCHAR) IS NULL OR l.sport = CAST(:sport AS VARCHAR))
              AND (CAST(:skillLevel AS VARCHAR) IS NULL OR l.skill_level = CAST(:skillLevel AS VARCHAR))
              AND (CAST(:fromTime AS TIMESTAMPTZ) IS NULL OR l.start_time >= CAST(:fromTime AS TIMESTAMPTZ))
              AND (CAST(:toTime AS TIMESTAMPTZ) IS NULL OR l.start_time <= CAST(:toTime AS TIMESTAMPTZ))
            ORDER BY l.start_time ASC
            """, nativeQuery = true)
    List<Lobby> discoverPublicLobbies(
            @Param("now") Instant now,
            @Param("sport") String sport,
            @Param("skillLevel") String skillLevel,
            @Param("fromTime") Instant fromTime,
            @Param("toTime") Instant toTime);

    @Query(value = """
            SELECT l.*
            FROM lobbies l
            JOIN venues v ON v.id = l.venue_id
            WHERE l.is_public = TRUE
              AND l.status IN ('OPEN', 'CONFIRMED')
              AND l.start_time > :now
              AND (CAST(:sport AS VARCHAR) IS NULL OR l.sport = CAST(:sport AS VARCHAR))
              AND (CAST(:skillLevel AS VARCHAR) IS NULL OR l.skill_level = CAST(:skillLevel AS VARCHAR))
              AND (CAST(:fromTime AS TIMESTAMPTZ) IS NULL OR l.start_time >= CAST(:fromTime AS TIMESTAMPTZ))
              AND (CAST(:toTime AS TIMESTAMPTZ) IS NULL OR l.start_time <= CAST(:toTime AS TIMESTAMPTZ))
              AND (
                6371.0 * acos(LEAST(1.0, GREATEST(-1.0,
                    cos(radians(:lat)) * cos(radians(v.latitude)) * cos(radians(v.longitude) - radians(:lng))
                    + sin(radians(:lat)) * sin(radians(v.latitude))
                )))
              ) <= :radiusKm
            ORDER BY l.start_time ASC
            """, nativeQuery = true)
    List<Lobby> discoverPublicLobbiesNearby(
            @Param("now") Instant now,
            @Param("sport") String sport,
            @Param("skillLevel") String skillLevel,
            @Param("fromTime") Instant fromTime,
            @Param("toTime") Instant toTime,
            @Param("lat") double lat,
            @Param("lng") double lng,
            @Param("radiusKm") double radiusKm);
}
