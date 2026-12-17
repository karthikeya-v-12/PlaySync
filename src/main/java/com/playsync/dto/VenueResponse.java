package com.playsync.dto;

import java.time.LocalTime;
import java.util.List;

public record VenueResponse(
        Long id,
        String name,
        String description,
        String address,
        String city,
        Double latitude,
        Double longitude,
        LocalTime openingTime,
        LocalTime closingTime,
        boolean active,
        List<ResourceResponse> resources) {
}
