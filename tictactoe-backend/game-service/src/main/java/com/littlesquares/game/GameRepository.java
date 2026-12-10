package com.littlesquares.game;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameRepository extends JpaRepository<GameRecord, UUID> {
    List<GameRecord> findTop10ByPlayerIdOrderByCreatedAtDesc(UUID playerId);
    Optional<GameRecord> findByIdAndPlayerId(UUID id, UUID playerId);
}
