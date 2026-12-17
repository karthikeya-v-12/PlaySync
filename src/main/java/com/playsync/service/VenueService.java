package com.playsync.service;

import com.playsync.dto.PooledSessionResponse;
import com.playsync.dto.ResourceAvailabilityResponse;
import com.playsync.dto.ResourceAvailabilityResponse.BlockedWindow;
import com.playsync.dto.ResourceResponse;
import com.playsync.dto.VenueResponse;
import com.playsync.entity.AllocationMode;
import com.playsync.entity.Booking;
import com.playsync.entity.PooledSession;
import com.playsync.entity.PooledSessionStatus;
import com.playsync.entity.Resource;
import com.playsync.entity.Sport;
import com.playsync.entity.Venue;
import com.playsync.exception.BadRequestException;
import com.playsync.exception.ResourceNotFoundException;
import com.playsync.repository.BookingRepository;
import com.playsync.repository.PooledSessionRepository;
import com.playsync.repository.ResourceRepository;
import com.playsync.repository.VenueRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VenueService {

    private final VenueRepository venueRepository;
    private final ResourceRepository resourceRepository;
    private final PooledSessionRepository pooledSessionRepository;
    private final BookingRepository bookingRepository;

    public VenueService(
            VenueRepository venueRepository,
            ResourceRepository resourceRepository,
            PooledSessionRepository pooledSessionRepository,
            BookingRepository bookingRepository) {
        this.venueRepository = venueRepository;
        this.resourceRepository = resourceRepository;
        this.pooledSessionRepository = pooledSessionRepository;
        this.bookingRepository = bookingRepository;
    }

    @Transactional(readOnly = true)
    public List<VenueResponse> listVenues(
            String city,
            Sport sport,
            Double lat,
            Double lng,
            Double radiusKm) {
        String normalizedCity = null;
        if (city != null && !city.isBlank()) {
            normalizedCity = city.trim();
        }
        String sportName = null;
        if (sport != null) {
            sportName = sport.name();
        }

        List<Venue> venues;
        if (lat != null || lng != null || radiusKm != null) {
            if (lat == null || lng == null || radiusKm == null) {
                throw new BadRequestException("lat, lng, and radiusKm must all be provided together.");
            }
            if (radiusKm <= 0) {
                throw new BadRequestException("radiusKm must be strictly positive.");
            }
            venues = venueRepository.findActiveVenuesNearby(normalizedCity, sportName, lat, lng, radiusKm);
        } else {
            venues = venueRepository.findActiveVenuesFiltered(normalizedCity, sportName);
        }

        if (venues.isEmpty()) {
            return List.of();
        }

        List<Long> venueIds = new ArrayList<>();
        for (Venue venue : venues) {
            venueIds.add(venue.getId());
        }

        Map<Long, List<ResourceResponse>> resourcesByVenue = new LinkedHashMap<>();
        List<Resource> resources = resourceRepository.findByVenueIdInAndActiveTrueOrderByIdAsc(venueIds);
        for (Resource resource : resources) {
            Long vId = resource.getVenue().getId();
            resourcesByVenue.computeIfAbsent(vId, key -> new ArrayList<>()).add(toResourceResponse(resource));
        }

        List<VenueResponse> responses = new ArrayList<>();
        for (Venue venue : venues) {
            List<ResourceResponse> venueResources = resourcesByVenue.getOrDefault(venue.getId(), List.of());
            responses.add(toVenueResponse(venue, venueResources));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public VenueResponse getVenue(Long venueId) {
        Venue venue = venueRepository.findByIdAndActiveTrue(venueId)
                .orElseThrow(() -> new ResourceNotFoundException("Venue not found: " + venueId));
        List<Resource> resources = resourceRepository.findByVenueIdAndActiveTrueOrderByIdAsc(venueId);
        List<ResourceResponse> resourceResponses = new ArrayList<>();
        for (Resource resource : resources) {
            resourceResponses.add(toResourceResponse(resource));
        }
        return toVenueResponse(venue, resourceResponses);
    }

    @Transactional(readOnly = true)
    public ResourceResponse getResource(Long resourceId) {
        Resource resource = resourceRepository.findActiveByIdWithVenue(resourceId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found: " + resourceId));
        return toResourceResponse(resource);
    }

    @Transactional(readOnly = true)
    public ResourceAvailabilityResponse getResourceAvailability(Long resourceId, LocalDate date) {
        Resource resource = resourceRepository.findActiveByIdWithVenue(resourceId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found: " + resourceId));
        Venue venue = resource.getVenue();

        LocalDate targetDate = date;
        if (targetDate == null) {
            targetDate = LocalDate.now(ZoneOffset.UTC);
        }

        Instant dayStart = targetDate.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant dayEnd = targetDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        List<BlockedWindow> blockedWindows = new ArrayList<>();
        List<PooledSessionResponse> sessionResponses = new ArrayList<>();

        if (resource.getAllocationMode() == AllocationMode.EXCLUSIVE) {
            List<Booking> bookings = bookingRepository.findActiveBookingsInWindow(resourceId, dayStart, dayEnd);
            for (Booking booking : bookings) {
                blockedWindows.add(new BlockedWindow(
                        booking.getStartTime(),
                        booking.getEndTime(),
                        booking.getBufferEndTime(),
                        booking.getStatus()));
            }
        } else {
            List<PooledSession> sessions = pooledSessionRepository
                    .findByResourceIdAndStartTimeGreaterThanEqualAndStartTimeLessThanOrderByStartTimeAsc(
                            resourceId, dayStart, dayEnd);
            for (PooledSession session : sessions) {
                sessionResponses.add(toPooledSessionResponse(session, resource));
            }
        }

        return new ResourceAvailabilityResponse(
                resource.getId(),
                resource.getName(),
                resource.getAllocationMode(),
                targetDate,
                venue.getOpeningTime(),
                venue.getClosingTime(),
                resource.getCleanupBufferMinutes(),
                blockedWindows,
                sessionResponses);
    }

    @Transactional(readOnly = true)
    public List<PooledSessionResponse> listUpcomingPooledSessions(Long resourceId) {
        Resource resource = resourceRepository.findActiveByIdWithVenue(resourceId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found: " + resourceId));
        if (resource.getAllocationMode() != AllocationMode.POOLED) {
            throw new BadRequestException("Resource " + resourceId + " is not a POOLED resource.");
        }
        List<PooledSession> sessions = pooledSessionRepository
                .findByResourceIdAndStatusAndStartTimeAfterOrderByStartTimeAsc(
                        resourceId, PooledSessionStatus.OPEN, Instant.now());
        List<PooledSessionResponse> responses = new ArrayList<>();
        for (PooledSession session : sessions) {
            responses.add(toPooledSessionResponse(session, resource));
        }
        return responses;
    }

    private VenueResponse toVenueResponse(Venue venue, List<ResourceResponse> resources) {
        return new VenueResponse(
                venue.getId(),
                venue.getName(),
                venue.getDescription(),
                venue.getAddress(),
                venue.getCity(),
                venue.getLatitude(),
                venue.getLongitude(),
                venue.getOpeningTime(),
                venue.getClosingTime(),
                venue.isActive(),
                resources);
    }

    private ResourceResponse toResourceResponse(Resource resource) {
        return new ResourceResponse(
                resource.getId(),
                resource.getVenue().getId(),
                resource.getVenue().getName(),
                resource.getName(),
                resource.getSport(),
                resource.getAllocationMode(),
                resource.getCleanupBufferMinutes(),
                resource.getPricePerHour(),
                resource.isActive());
    }

    private PooledSessionResponse toPooledSessionResponse(PooledSession session, Resource resource) {
        int remainingSpots = Math.max(0, session.getMaxCapacity() - session.getBookedSpots());
        return new PooledSessionResponse(
                session.getId(),
                resource.getId(),
                resource.getName(),
                session.getTitle(),
                session.getStartTime(),
                session.getEndTime(),
                session.getMaxCapacity(),
                session.getBookedSpots(),
                remainingSpots,
                session.getPricePerSpot(),
                session.getStatus());
    }
}
