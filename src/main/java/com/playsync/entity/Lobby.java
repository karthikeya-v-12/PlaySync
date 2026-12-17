package com.playsync.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "lobbies")
public class Lobby {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false, unique = true)
    private Booking booking;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "host_user_id", nullable = false)
    private User hostUser;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resource_id", nullable = false)
    private Resource resource;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "venue_id", nullable = false)
    private Venue venue;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "sport", nullable = false, length = 40)
    private Sport sport;

    @Enumerated(EnumType.STRING)
    @Column(name = "skill_level", nullable = false, length = 20)
    private SkillLevel skillLevel;

    @Column(name = "max_players", nullable = false)
    private Integer maxPlayers;

    @Column(name = "min_quorum", nullable = false)
    private Integer minQuorum;

    @Column(name = "current_players", nullable = false)
    private Integer currentPlayers;

    @Column(name = "is_public", nullable = false)
    private boolean publicLobby;

    @Column(name = "invite_code", unique = true, length = 32)
    private String inviteCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private LobbyStatus status;

    @Column(name = "start_time", nullable = false)
    private Instant startTime;

    @Column(name = "end_time", nullable = false)
    private Instant endTime;

    @Column(name = "hold_expires_at", nullable = false)
    private Instant holdExpiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Lobby() {
    }

    public Lobby(
            Booking booking,
            User hostUser,
            Resource resource,
            Venue venue,
            String title,
            Sport sport,
            SkillLevel skillLevel,
            Integer maxPlayers,
            Integer minQuorum,
            Integer currentPlayers,
            boolean publicLobby,
            String inviteCode,
            LobbyStatus status,
            Instant startTime,
            Instant endTime,
            Instant holdExpiresAt) {
        this.booking = booking;
        this.hostUser = hostUser;
        this.resource = resource;
        this.venue = venue;
        this.title = title;
        this.sport = sport;
        this.skillLevel = skillLevel;
        this.maxPlayers = maxPlayers;
        this.minQuorum = minQuorum;
        this.currentPlayers = currentPlayers;
        this.publicLobby = publicLobby;
        this.inviteCode = inviteCode;
        this.status = status;
        this.startTime = startTime;
        this.endTime = endTime;
        this.holdExpiresAt = holdExpiresAt;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Booking getBooking() {
        return booking;
    }

    public User getHostUser() {
        return hostUser;
    }

    public Resource getResource() {
        return resource;
    }

    public Venue getVenue() {
        return venue;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public Sport getSport() {
        return sport;
    }

    public SkillLevel getSkillLevel() {
        return skillLevel;
    }

    public void setSkillLevel(SkillLevel skillLevel) {
        this.skillLevel = skillLevel;
    }

    public Integer getMaxPlayers() {
        return maxPlayers;
    }

    public Integer getMinQuorum() {
        return minQuorum;
    }

    public Integer getCurrentPlayers() {
        return currentPlayers;
    }

    public void setCurrentPlayers(Integer currentPlayers) {
        this.currentPlayers = currentPlayers;
    }

    public boolean isPublicLobby() {
        return publicLobby;
    }

    public void setPublicLobby(boolean publicLobby) {
        this.publicLobby = publicLobby;
    }

    public String getInviteCode() {
        return inviteCode;
    }

    public void setInviteCode(String inviteCode) {
        this.inviteCode = inviteCode;
    }

    public LobbyStatus getStatus() {
        return status;
    }

    public void setStatus(LobbyStatus status) {
        this.status = status;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public Instant getEndTime() {
        return endTime;
    }

    public Instant getHoldExpiresAt() {
        return holdExpiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
