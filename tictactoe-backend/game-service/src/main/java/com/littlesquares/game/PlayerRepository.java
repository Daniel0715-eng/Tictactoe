package com.littlesquares.game;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlayerRepository extends JpaRepository<PlayerProfile, UUID> {
}
