package com.playsync.repository;

import com.playsync.entity.Resource;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResourceRepository extends JpaRepository<Resource, Long> {

    List<Resource> findByVenueIdAndActiveTrueOrderByIdAsc(Long venueId);

    List<Resource> findByVenueIdInAndActiveTrueOrderByIdAsc(Collection<Long> venueIds);

    @Query("SELECT r FROM Resource r JOIN FETCH r.venue WHERE r.id = :id AND r.active = true")
    Optional<Resource> findActiveByIdWithVenue(@Param("id") Long id);
}
