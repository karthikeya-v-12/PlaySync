package com.playsync.controller;

import com.playsync.dto.PooledSessionResponse;
import com.playsync.dto.ResourceAvailabilityResponse;
import com.playsync.dto.ResourceResponse;
import com.playsync.dto.VenueResponse;
import com.playsync.entity.Sport;
import com.playsync.service.VenueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Venues & Resources", description = "Public venue, resource, and availability browsing")
public class VenueController {

    private final VenueService venueService;

    public VenueController(VenueService venueService) {
        this.venueService = venueService;
    }

    @GetMapping("/venues")
    @Operation(summary = "Browse active venues with optional city, sport, and Haversine radius filters")
    public ResponseEntity<List<VenueResponse>> listVenues(
            @RequestParam(required = false) String city,
            @RequestParam(required = false) Sport sport,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) Double radiusKm) {
        return ResponseEntity.ok(venueService.listVenues(city, sport, lat, lng, radiusKm));
    }

    @GetMapping("/venues/{id}")
    @Operation(summary = "Get venue details and its active resources")
    public ResponseEntity<VenueResponse> getVenue(@PathVariable Long id) {
        return ResponseEntity.ok(venueService.getVenue(id));
    }

    @GetMapping("/resources/{id}")
    @Operation(summary = "Get resource configuration details")
    public ResponseEntity<ResourceResponse> getResource(@PathVariable Long id) {
        return ResponseEntity.ok(venueService.getResource(id));
    }

    @GetMapping("/resources/{id}/availability")
    @Operation(summary = "Get blocked exclusive windows or pooled sessions for a resource on a given UTC date")
    public ResponseEntity<ResourceAvailabilityResponse> getAvailability(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(venueService.getResourceAvailability(id, date));
    }

    @GetMapping("/resources/{id}/sessions")
    @Operation(summary = "List upcoming open pooled sessions for a POOLED resource")
    public ResponseEntity<List<PooledSessionResponse>> listUpcomingSessions(@PathVariable Long id) {
        return ResponseEntity.ok(venueService.listUpcomingPooledSessions(id));
    }
}
