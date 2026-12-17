package com.playsync.repository;

import com.playsync.entity.Venue;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VenueRepository extends JpaRepository<Venue, Long> {

    List<Venue> findByActiveTrueOrderByIdAsc();

    Optional<Venue> findByIdAndActiveTrue(Long id);

    @Query(value = """
            SELECT DISTINCT v.*
            FROM venues v
            LEFT JOIN resources r ON r.venue_id = v.id AND r.active = TRUE
            WHERE v.active = TRUE
              AND (CAST(:city AS VARCHAR) IS NULL OR LOWER(v.city) = LOWER(CAST(:city AS VARCHAR)))
              AND (CAST(:sport AS VARCHAR) IS NULL OR r.sport = CAST(:sport AS VARCHAR))
              AND (
                6371.0 * acos(LEAST(1.0, GREATEST(-1.0,
                    cos(radians(:lat)) * cos(radians(v.latitude)) * cos(radians(v.longitude) - radians(:lng))
                    + sin(radians(:lat)) * sin(radians(v.latitude))
                )))
              ) <= :radiusKm
            ORDER BY v.id ASC
            """, nativeQuery = true)
    List<Venue> findActiveVenuesNearby(
            @Param("city") String city,
            @Param("sport") String sport,
            @Param("lat") double lat,
            @Param("lng") double lng,
            @Param("radiusKm") double radiusKm);

    @Query(value = """
            SELECT DISTINCT v.*
            FROM venues v
            LEFT JOIN resources r ON r.venue_id = v.id AND r.active = TRUE
            WHERE v.active = TRUE
              AND (CAST(:city AS VARCHAR) IS NULL OR LOWER(v.city) = LOWER(CAST(:city AS VARCHAR)))
              AND (CAST(:sport AS VARCHAR) IS NULL OR r.sport = CAST(:sport AS VARCHAR))
            ORDER BY v.id ASC
            """, nativeQuery = true)
    List<Venue> findActiveVenuesFiltered(
            @Param("city") String city,
            @Param("sport") String sport);
}
