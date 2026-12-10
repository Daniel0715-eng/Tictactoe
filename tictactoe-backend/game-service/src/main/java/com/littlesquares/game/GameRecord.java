package com.littlesquares.game;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "game_records")
public class GameRecord {
    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID playerId;

    @Column(nullable = false, length = 9)
    private String board;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(nullable = false)
    private Instant createdAt;

    protected GameRecord() {
    }

    public GameRecord(UUID playerId) {
        this.id = UUID.randomUUID();
        this.playerId = playerId;
        this.board = ".........";
        this.status = "ACTIVE";
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getPlayerId() { return playerId; }
    public String getBoard() { return board; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setBoard(String board) { this.board = board; }
    public void setStatus(String status) { this.status = status; }
}
