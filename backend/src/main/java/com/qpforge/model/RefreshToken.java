package com.qpforge.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public Long userId;
    @Column(unique = true) public String tokenHash;
    public Instant expiresAt;
    public boolean revoked;
    public Instant revokedAt;
}
