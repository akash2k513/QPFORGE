package com.qpforge.service;

import com.qpforge.model.RefreshToken;
import com.qpforge.model.User;
import com.qpforge.repo.RefreshTokenRepo;
import com.qpforge.repo.UserRepo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {
    private UserRepo users;
    private RefreshTokenRepo tokens;
    private BCryptPasswordEncoder encoder;
    private AuthService auth;
    private User user;
    private final List<RefreshToken> saved = new ArrayList<>();

    @BeforeEach
    void setUp() {
        users = mock(UserRepo.class);
        tokens = mock(RefreshTokenRepo.class);
        encoder = new BCryptPasswordEncoder(4); // cheap for tests
        auth = new AuthService(users, tokens, encoder);
        ReflectionTestUtils.setField(auth, "refreshDays", 7L);
        user = new User();
        user.id = 1L;
        user.email = "teacher@example.com";
        user.name = "Teacher";
        user.passwordHash = encoder.encode("correct-horse9");
        when(users.findById(1L)).thenReturn(Optional.of(user));
        when(users.findByEmailIgnoreCase("teacher@example.com")).thenReturn(Optional.of(user));
        when(users.save(any(User.class))).thenAnswer(i -> i.getArgument(0));
        when(tokens.save(any(RefreshToken.class))).thenAnswer(i -> {
            saved.add(i.getArgument(0));
            return i.getArgument(0);
        });
    }

    private static int status(ResponseStatusException e) { return e.getStatusCode().value(); }

    @Test
    void rotationRevokesTheOldTokenAndIssuesANewOne() {
        String raw = auth.issueRefresh(user);
        RefreshToken first = saved.get(0);
        when(tokens.findByTokenHash(first.tokenHash)).thenReturn(Optional.of(first));

        AuthService.Rotated r = auth.rotate(raw);

        assertTrue(first.revoked);
        assertNotEquals(raw, r.refreshToken());
        assertEquals(user, r.user());
    }

    @Test
    void reusingATokenRightAfterRotationDoesNotSignEveryoneOut() {
        String raw = auth.issueRefresh(user);
        RefreshToken first = saved.get(0);
        when(tokens.findByTokenHash(first.tokenHash)).thenReturn(Optional.of(first));
        auth.rotate(raw);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> auth.rotate(raw));
        assertEquals(401, status(e));
        verify(tokens, never()).revokeAll(any(), any());
    }

    @Test
    void reusingAnOldTokenLaterRevokesAllSessions() {
        String raw = auth.issueRefresh(user);
        RefreshToken first = saved.get(0);
        when(tokens.findByTokenHash(first.tokenHash)).thenReturn(Optional.of(first));
        auth.rotate(raw);
        first.revokedAt = Instant.now().minusSeconds(60);

        assertThrows(ResponseStatusException.class, () -> auth.rotate(raw));
        verify(tokens).revokeAll(eq(1L), any());
    }

    @Test
    void expiredTokenIsRejected() {
        String raw = auth.issueRefresh(user);
        RefreshToken first = saved.get(0);
        first.expiresAt = Instant.now().minusSeconds(5);
        when(tokens.findByTokenHash(first.tokenHash)).thenReturn(Optional.of(first));

        assertEquals(401, status(assertThrows(ResponseStatusException.class, () -> auth.rotate(raw))));
    }

    @Test
    void unknownTokenIsRejected() {
        assertEquals(401, status(assertThrows(ResponseStatusException.class, () -> auth.rotate("not-a-real-token"))));
    }

    @Test
    void accountLocksAfterFiveWrongPasswords() {
        for (int i = 0; i < 5; i++) {
            ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> auth.login("teacher@example.com", "wrong-password1"));
            assertEquals(401, status(e));
        }
        // even the correct password is refused while locked
        ResponseStatusException locked = assertThrows(ResponseStatusException.class, () -> auth.login("teacher@example.com", "correct-horse9"));
        assertEquals(429, status(locked));
    }

    @Test
    void correctPasswordSignsIn() {
        assertEquals(user, auth.login("teacher@example.com", "correct-horse9"));
    }

    @Test
    void registerStoresAHashedPasswordAndLowercasesTheEmail() {
        User u = auth.register("Ann", "Ann@Example.com", "correct-horse9");
        assertEquals("ann@example.com", u.email);
        assertNotEquals("correct-horse9", u.passwordHash);
        assertTrue(encoder.matches("correct-horse9", u.passwordHash));
    }

    @Test
    void registerRejectsWeakPasswords() {
        assertThrows(ResponseStatusException.class, () -> auth.register("Ann", "ann@example.com", "short1"));
        assertThrows(ResponseStatusException.class, () -> auth.register("Ann", "ann@example.com", "onlyletterspassword"));
    }
}
