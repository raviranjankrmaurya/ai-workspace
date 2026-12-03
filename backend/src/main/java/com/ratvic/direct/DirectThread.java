package com.ratvic.direct;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "direct_threads")
public class DirectThread {

    @Id
    private UUID id;

    @Column(name = "user_a", nullable = false)
    private UUID userA;

    @Column(name = "user_b", nullable = false)
    private UUID userB;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected DirectThread() {
    }

    public DirectThread(UUID first, UUID second) {
        this.id = UUID.randomUUID();
        // canonical order keeps one thread per pair
        boolean firstIsSmaller = first.compareTo(second) <= 0;
        this.userA = firstIsSmaller ? first : second;
        this.userB = firstIsSmaller ? second : first;
    }

    public UUID getId() { return id; }
    public UUID getUserA() { return userA; }
    public UUID getUserB() { return userB; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public boolean involves(UUID userId) {
        return userA.equals(userId) || userB.equals(userId);
    }

    public UUID peerOf(UUID userId) {
        return userA.equals(userId) ? userB : userA;
    }

    public void touch() {
        this.updatedAt = Instant.now();
    }
}
