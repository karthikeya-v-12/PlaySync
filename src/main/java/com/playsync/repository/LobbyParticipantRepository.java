package com.playsync.repository;

import com.playsync.entity.LobbyParticipant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LobbyParticipantRepository extends JpaRepository<LobbyParticipant, Long> {

    @Query("SELECT lp FROM LobbyParticipant lp WHERE lp.lobby.id = :lobbyId ORDER BY lp.joinedAt ASC")
    List<LobbyParticipant> findByLobbyIdOrderByJoinedAtAsc(@Param("lobbyId") Long lobbyId);

    boolean existsByLobbyIdAndUserId(Long lobbyId, Long userId);

    Optional<LobbyParticipant> findByLobbyIdAndUserId(Long lobbyId, Long userId);
}
