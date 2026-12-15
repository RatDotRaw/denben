package com.ratdotraw.BigSite.auth.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("users")
public class UserEntity {

    @Id
    private Long id;
    private String email;
    private String username;
    private String passwordHash;
    private String role;
    private Instant createdAt;
    private Boolean enabled;

    private UserEntity(Long id, String username, String email, String passwordHash, Instant createdAt, boolean enabled) {
        this.id = id;
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = "USER";
        this.createdAt = createdAt;
        this.enabled = enabled;
    }

    public static UserEntity register(String username, String email, String passwordHash) {
        return new UserEntity(UUID.randomUUID().getMostSignificantBits(), username, email.trim().toLowerCase(), passwordHash, Instant.now(), true);
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Boolean isEnabled() {
        return enabled;
    }
}