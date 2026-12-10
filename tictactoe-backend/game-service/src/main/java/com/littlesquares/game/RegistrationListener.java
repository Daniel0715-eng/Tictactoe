package com.littlesquares.game;

import com.littlesquares.contracts.UserRegisteredEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class RegistrationListener {
    private final PlayerRepository players;

    public RegistrationListener(PlayerRepository players) {
        this.players = players;
    }

    @KafkaListener(topics = "users.registered")
    public void onUserRegistered(UserRegisteredEvent event) {
        UUID userId = UUID.fromString(event.userId());
        if (!players.existsById(userId)) {
            Instant registeredAt = event.registeredAt() == null ? Instant.now() : event.registeredAt();
            players.save(new PlayerProfile(userId, event.email(), event.displayName(), registeredAt));
        }
    }
}
