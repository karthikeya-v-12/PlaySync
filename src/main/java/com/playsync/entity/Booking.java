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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "bookings")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resource_id", nullable = false)
    private Resource resource;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pooled_session_id")
    private PooledSession pooledSession;

    @Enumerated(EnumType.STRING)
    @Column(name = "allocation_mode", nullable = false, length = 20)
    private AllocationMode allocationMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BookingStatus status;

    @Column(name = "start_time", nullable = false)
    private Instant startTime;

    @Column(name = "end_time", nullable = false)
    private Instant endTime;

    @Column(name = "buffer_end_time", nullable = false)
    private Instant bufferEndTime;

    @Column(name = "spots", nullable = false)
    private Integer spots;

    @Column(name = "total_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalPrice;

    @Column(name = "hold_expires_at")
    private Instant holdExpiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Booking() {
    }

    public Booking(
            User user,
            Resource resource,
            PooledSession pooledSession,
            AllocationMode allocationMode,
            BookingStatus status,
            Instant startTime,
            Instant endTime,
            Instant bufferEndTime,
            Integer spots,
            BigDecimal totalPrice,
            Instant holdExpiresAt) {
        this.user = user;
        this.resource = resource;
        this.pooledSession = pooledSession;
        this.allocationMode = allocationMode;
        this.status = status;
        this.startTime = startTime;
        this.endTime = endTime;
        this.bufferEndTime = bufferEndTime;
        this.spots = spots;
        this.totalPrice = totalPrice;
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

    public User getUser() {
        return user;
    }

    public Resource getResource() {
        return resource;
    }

    public PooledSession getPooledSession() {
        return pooledSession;
    }

    public AllocationMode getAllocationMode() {
        return allocationMode;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public void setStatus(BookingStatus status) {
        this.status = status;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public Instant getEndTime() {
        return endTime;
    }

    public Instant getBufferEndTime() {
        return bufferEndTime;
    }

    public Integer getSpots() {
        return spots;
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    public Instant getHoldExpiresAt() {
        return holdExpiresAt;
    }

    public void setHoldExpiresAt(Instant holdExpiresAt) {
        this.holdExpiresAt = holdExpiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
