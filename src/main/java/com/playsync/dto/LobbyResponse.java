package com.playsync.dto;

import com.playsync.entity.BookingStatus;
import com.playsync.entity.LobbyStatus;
import com.playsync.entity.SkillLevel;
import com.playsync.entity.Sport;
import java.time.Instant;
import java.util.List;

public record LobbyResponse(
        Long id,
        Long bookingId,
        BookingStatus bookingStatus,
        Long hostUserId,
        Long resourceId,
        String resourceName,
        Long venueId,
        String venueName,
        String title,
        Sport sport,
        SkillLevel skillLevel,
        Integer maxPlayers,
        Integer minQuorum,
        Integer currentPlayers,
        boolean isPublic,
        String inviteCode,
        LobbyStatus status,
        Instant startTime,
        Instant endTime,
        Instant holdExpiresAt,
        List<Long> participantUserIds,
        Instant createdAt) {
}
