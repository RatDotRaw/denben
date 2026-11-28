package com.ratdotraw.BigSite.auth.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.PersistenceCreator;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("users")
public class User implements Persistable<UUID> {

    @Id
    private final UUID id;
    private final String email;
    private final String passwordHash;
    private final Instant createdAt;

    @Transient
    private final boolean isNew;

    // Used by Spring Data when loading from the DB
    @PersistenceCreator
    User(UUID id, String email, String passwordHash, Instant createdAt) {
        this(id, email, passwordHash, createdAt, false);
    }

    private User(UUID id, String email, String passwordHash, Instant createdAt, boolean isNew) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.createdAt = createdAt;
        this.isNew = isNew;
    }

    public static User register(String email, String passwordHash) {
        return new User(UUID.randomUUID(), email.trim().toLowerCase(), passwordHash, Instant.now(), true);
    }

    @Override public UUID getId() { return id; }
    @Override public boolean isNew() { return isNew; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Instant getCreatedAt() { return createdAt; }
}