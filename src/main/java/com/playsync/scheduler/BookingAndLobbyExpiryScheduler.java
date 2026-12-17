package com.playsync.scheduler;

import com.playsync.entity.AllocationMode;
import com.playsync.entity.Booking;
import com.playsync.entity.BookingStatus;
import com.playsync.entity.Lobby;
import com.playsync.entity.LobbyStatus;
import com.playsync.entity.WaitlistStatus;
import com.playsync.entity.WaitlistTargetType;
import com.playsync.repository.BookingRepository;
import com.playsync.repository.LobbyRepository;
import com.playsync.repository.PooledSessionRepository;
import com.playsync.repository.WaitlistEntryRepository;
import com.playsync.service.WaitlistService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class BookingAndLobbyExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(BookingAndLobbyExpiryScheduler.class);

    private final BookingRepository bookingRepository;
    private final LobbyRepository lobbyRepository;
    private final PooledSessionRepository pooledSessionRepository;
    private final WaitlistEntryRepository waitlistEntryRepository;
    private final WaitlistService waitlistService;
    private final TransactionTemplate transactionTemplate;

    public BookingAndLobbyExpiryScheduler(
            BookingRepository bookingRepository,
            LobbyRepository lobbyRepository,
            PooledSessionRepository pooledSessionRepository,
            WaitlistEntryRepository waitlistEntryRepository,
            WaitlistService waitlistService,
            TransactionTemplate transactionTemplate) {
        this.bookingRepository = bookingRepository;
        this.lobbyRepository = lobbyRepository;
        this.pooledSessionRepository = pooledSessionRepository;
        this.waitlistEntryRepository = waitlistEntryRepository;
        this.waitlistService = waitlistService;
        this.transactionTemplate = transactionTemplate;
    }

    @Scheduled(fixedDelayString = "${playsync.scheduler.expiry-interval-ms:15000}")
    public void expireStaleHoldsAndLobbies() {
        Instant now = Instant.now();

        List<Booking> expiredHolds = bookingRepository.findExpiredHeldBookings(now);
        for (Booking stale : expiredHolds) {
            expireHeldBooking(stale.getId());
        }

        List<Lobby> expiredLobbies = lobbyRepository.findByStatusAndHoldExpiresAtBefore(LobbyStatus.OPEN, now);
        for (Lobby staleLobby : expiredLobbies) {
            expireOpenLobby(staleLobby.getId());
        }
    }

    private void expireHeldBooking(Long bookingId) {
        transactionTemplate.executeWithoutResult(status -> {
            Optional<Booking> opt = bookingRepository.findByIdForUpdate(bookingId);
            if (opt.isEmpty()) {
                return;
            }
            Booking booking = opt.get();
            Instant now = Instant.now();
            if (booking.getStatus() != BookingStatus.HELD
                    || booking.getHoldExpiresAt() == null
                    || !booking.getHoldExpiresAt().isBefore(now)) {
                return;
            }

            booking.setStatus(BookingStatus.EXPIRED);
            booking.setHoldExpiresAt(null);
            bookingRepository.saveAndFlush(booking);

            if (booking.getAllocationMode() == AllocationMode.POOLED && booking.getPooledSession() != null) {
                waitlistService.handleFreedPooledSpots(booking.getPooledSession().getId(), booking.getSpots());
            }
            log.debug("Expired HELD booking {}", bookingId);
        });
    }

    private void expireOpenLobby(Long lobbyId) {
        transactionTemplate.executeWithoutResult(status -> {
            Optional<Lobby> opt = lobbyRepository.findByIdForUpdate(lobbyId);
            if (opt.isEmpty()) {
                return;
            }
            Lobby lobby = opt.get();
            Instant now = Instant.now();
            if (lobby.getStatus() != LobbyStatus.OPEN
                    || !lobby.getHoldExpiresAt().isBefore(now)
                    || lobby.getCurrentPlayers() >= lobby.getMinQuorum()) {
                return;
            }

            lobby.setStatus(LobbyStatus.EXPIRED);
            Booking booking = lobby.getBooking();
            booking.setStatus(BookingStatus.EXPIRED);
            booking.setHoldExpiresAt(null);

            if (booking.getAllocationMode() == AllocationMode.POOLED && booking.getPooledSession() != null) {
                pooledSessionRepository.releaseSpotsAtomically(booking.getPooledSession().getId(), booking.getSpots());
            }

            waitlistEntryRepository.resolveActiveEntriesForTarget(
                    WaitlistTargetType.LOBBY,
                    lobbyId,
                    WaitlistStatus.EXPIRED,
                    now);

            lobbyRepository.saveAndFlush(lobby);
            log.debug("Expired OPEN lobby {} without quorum", lobbyId);
        });
    }
}
