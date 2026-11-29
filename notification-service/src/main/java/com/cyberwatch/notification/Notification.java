package com.cyberwatch.notification;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Une notification envoyée pour une alerte de detection-service.
 * Stockée dans la table "notifications" de PostgreSQL.
 */
@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // unique = true : une seule notification par événement, même si
    // detection-service renvoie la même alerte à chaque interrogation.
    @Column(nullable = false, unique = true)
    private Long eventId;

    @Column(nullable = false)
    private String message;

    @Column(nullable = false)
    private Instant createdAt;

    // true si la notification a bien été transmise au canal externe (webhook ou logs)
    private boolean delivered;

    protected Notification() {
        // constructeur requis par JPA
    }

    public Notification(Long eventId, String message) {
        this.eventId = eventId;
        this.message = message;
        this.createdAt = Instant.now();
        this.delivered = false;
    }

    public Long getId() {
        return id;
    }

    public Long getEventId() {
        return eventId;
    }

    public String getMessage() {
        return message;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isDelivered() {
        return delivered;
    }

    public void markDelivered() {
        this.delivered = true;
    }
}
