package com.ratdotraw.BigSite.auth.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("users")
public class User {

    @Id
    private Long id;
    private String email;
    private String username;
    private String passwordHash;
    private Instant createdAt;
    private Boolean enabled;

    private User(Long id, String email, String passwordHash, Instant createdAt, boolean enabled) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.createdAt = createdAt;
        this.enabled = enabled;
    }

    public static User register(String email, String passwordHash) {
        return new User(UUID.randomUUID(), email.trim().toLowerCase(), passwordHash, Instant.now(), true);
    }
}