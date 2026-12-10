package com.littlesquares.game;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "player_profiles")
public class PlayerProfile {
    @Id
    private UUID id;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(nullable = false, length = 80)
    private String displayName;

    @Column(nullable = false)
    private Instant registeredAt;

    protected PlayerProfile() {
    }

    public PlayerProfile(UUID id, String email, String displayName, Instant registeredAt) {
        this.id = id;
        this.email = email;
        this.displayName = displayName;
        this.registeredAt = registeredAt;
    }

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getDisplayName() { return displayName; }
}
