package com.qpforge.security;

import com.qpforge.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Date;

@Component
public class JwtService {
    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    @Value("${qpforge.security.jwt-secret:}") private String secret;
    @Value("${qpforge.security.access-minutes:15}") private long accessMinutes;
    private SecretKey key;

    @PostConstruct
    void init() {
        byte[] bytes;
        if (secret == null || secret.length() < 32) {
            log.warn("JWT_SECRET is not set (or shorter than 32 characters). Using a random key; sign-ins reset on every restart. Set JWT_SECRET for production.");
            bytes = new byte[48];
            new SecureRandom().nextBytes(bytes);
        } else {
            bytes = secret.getBytes(StandardCharsets.UTF_8);
        }
        key = Keys.hmacShaKeyFor(bytes);
    }

    public long accessSeconds() { return accessMinutes * 60; }

    public String access(User u) {
        Instant now = Instant.now();
        return Jwts.builder().issuer("qpforge").subject(String.valueOf(u.id))
                .claim("email", u.email).claim("role", u.role)
                .issuedAt(Date.from(now)).expiration(Date.from(now.plusSeconds(accessSeconds())))
                .signWith(key).compact();
    }

    public AuthUser parse(String token) {
        Claims c = Jwts.parser().verifyWith(key).requireIssuer("qpforge").build().parseSignedClaims(token).getPayload();
        return new AuthUser(Long.valueOf(c.getSubject()), c.get("email", String.class), c.get("role", String.class));
    }
}
