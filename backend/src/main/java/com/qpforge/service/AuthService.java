package com.qpforge.service;

import com.qpforge.model.RefreshToken;
import com.qpforge.model.User;
import com.qpforge.repo.RefreshTokenRepo;
import com.qpforge.repo.UserRepo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class AuthService {
    private static final int MAX_FAILS = 5;
    private static final Duration LOCK = Duration.ofMinutes(15);
    private final UserRepo users;
    private final RefreshTokenRepo tokens;
    private final PasswordEncoder encoder;
    private final String dummyHash;
    private final SecureRandom random = new SecureRandom();
    @Value("${qpforge.security.refresh-days:7}") private long refreshDays;

    public AuthService(UserRepo users, RefreshTokenRepo tokens, PasswordEncoder encoder) {
        this.users = users;
        this.tokens = tokens;
        this.encoder = encoder;
        this.dummyHash = encoder.encode("not-a-real-password"); // keeps timing similar for unknown emails
    }

    public record Rotated(User user, String refreshToken) {}

    public long refreshSeconds() { return refreshDays * 86_400; }

    public User get(Long id) {
        return users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in."));
    }

    public User register(String name, String email, String password) {
        email = email.trim().toLowerCase();
        checkPassword(password, email);
        if (users.findByEmailIgnoreCase(email).isPresent())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists.");
        User u = new User();
        u.name = name.trim();
        u.email = email;
        u.passwordHash = encoder.encode(password);
        return users.save(u);
    }

    public User login(String email, String password) {
        User u = users.findByEmailIgnoreCase(email.trim()).orElse(null);
        if (u == null) {
            encoder.matches(password, dummyHash);
            throw bad();
        }
        if (u.lockedUntil != null && u.lockedUntil.isAfter(Instant.now()))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many failed attempts. Try again in 15 minutes.");
        if (!encoder.matches(password, u.passwordHash)) {
            u.failedAttempts++;
            if (u.failedAttempts >= MAX_FAILS) { u.lockedUntil = Instant.now().plus(LOCK); u.failedAttempts = 0; }
            users.save(u);
            throw bad();
        }
        u.failedAttempts = 0;
        u.lockedUntil = null;
        return users.save(u);
    }

    private ResponseStatusException bad() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Incorrect email or password.");
    }

    @Transactional
    public String issueRefresh(User u) {
        byte[] b = new byte[32];
        random.nextBytes(b);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
        RefreshToken t = new RefreshToken();
        t.userId = u.id;
        t.tokenHash = sha256(raw);
        t.expiresAt = Instant.now().plusSeconds(refreshSeconds());
        tokens.save(t);
        return raw;
    }

    /** One-time-use refresh tokens: each refresh revokes the old token and issues a new one. */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public Rotated rotate(String raw) {
        RefreshToken t = tokens.findByTokenHash(sha256(raw))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in."));
        Instant now = Instant.now();
        if (t.revoked) {
            // Reusing an old token long after rotation looks like theft: sign the user out everywhere.
            if (t.revokedAt == null || t.revokedAt.isBefore(now.minusSeconds(10))) tokens.revokeAll(t.userId, now);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in.");
        }
        if (t.expiresAt.isBefore(now)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in.");
        t.revoked = true;
        t.revokedAt = now;
        tokens.save(t);
        User u = get(t.userId);
        return new Rotated(u, issueRefresh(u));
    }

    @Transactional
    public void logout(String raw) {
        tokens.findByTokenHash(sha256(raw)).ifPresent(t -> { t.revoked = true; t.revokedAt = Instant.now(); tokens.save(t); });
    }

    @Transactional
    public void logoutEverywhere(Long userId) { tokens.revokeAll(userId, Instant.now()); }

    @Transactional
    public void changePassword(Long userId, String current, String next) {
        User u = get(userId);
        if (!encoder.matches(current, u.passwordHash))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Your current password is incorrect.");
        checkPassword(next, u.email);
        u.passwordHash = encoder.encode(next);
        users.save(u);
        tokens.revokeAll(userId, Instant.now());
    }

    private static void checkPassword(String p, String email) {
        if (p == null || p.length() < 10)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at least 10 characters.");
        if (p.length() > 128) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password is too long.");
        if (!p.matches(".*[A-Za-z].*") || !p.matches(".*\\d.*"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must contain letters and at least one number.");
        if (p.toLowerCase().contains(email.split("@")[0]) && email.split("@")[0].length() > 3)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must not contain your email name.");
    }

    private static String sha256(String s) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
}
