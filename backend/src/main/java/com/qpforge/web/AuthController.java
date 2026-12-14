package com.qpforge.web;

import com.qpforge.model.User;
import com.qpforge.security.AuthUser;
import com.qpforge.security.JwtService;
import com.qpforge.service.AuthService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private static final String COOKIE = "qpforge_rt";
    private final AuthService auth;
    private final JwtService jwt;
    @Value("${qpforge.security.cookie-secure:false}") private boolean secure;

    public AuthController(AuthService auth, JwtService jwt) { this.auth = auth; this.jwt = jwt; }

    record RegisterReq(@NotBlank @Size(max = 80) String name, @NotBlank @Email @Size(max = 200) String email,
                       @NotBlank @Size(max = 128) String password) {}
    record LoginReq(@NotBlank @Size(max = 200) String email, @NotBlank @Size(max = 128) String password) {}
    record PasswordReq(@NotBlank @Size(max = 128) String currentPassword, @NotBlank @Size(max = 128) String newPassword) {}

    private Map<String, Object> view(User u) {
        return Map.of("id", u.id, "name", u.name, "email", u.email, "role", u.role);
    }

    private Map<String, Object> session(User u, String refresh, HttpServletResponse res) {
        cookie(res, refresh, Duration.ofSeconds(auth.refreshSeconds()));
        return Map.of("accessToken", jwt.access(u), "expiresIn", jwt.accessSeconds(), "user", view(u));
    }

    private void cookie(HttpServletResponse res, String value, Duration age) {
        ResponseCookie c = ResponseCookie.from(COOKIE, value).httpOnly(true).secure(secure)
                .sameSite("Strict").path("/api/auth").maxAge(age).build();
        res.addHeader(HttpHeaders.SET_COOKIE, c.toString());
    }

    @PostMapping("/register")
    public Map<String, Object> register(@Valid @RequestBody RegisterReq r, HttpServletResponse res) {
        User u = auth.register(r.name(), r.email(), r.password());
        return session(u, auth.issueRefresh(u), res);
    }

    @PostMapping("/login")
    public Map<String, Object> login(@Valid @RequestBody LoginReq r, HttpServletResponse res) {
        User u = auth.login(r.email(), r.password());
        return session(u, auth.issueRefresh(u), res);
    }

    @PostMapping("/refresh")
    public Map<String, Object> refresh(@CookieValue(name = COOKIE, required = false) String raw, HttpServletResponse res) {
        if (raw == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in.");
        try {
            AuthService.Rotated r = auth.rotate(raw);
            return session(r.user(), r.refreshToken(), res);
        } catch (ResponseStatusException e) {
            cookie(res, "", Duration.ZERO);
            throw e;
        }
    }

    @PostMapping("/logout")
    public Map<String, String> logout(@CookieValue(name = COOKIE, required = false) String raw, HttpServletResponse res) {
        if (raw != null) auth.logout(raw);
        cookie(res, "", Duration.ZERO);
        return Map.of("message", "Signed out");
    }

    @PostMapping("/logout-all")
    public Map<String, String> logoutAll(@AuthenticationPrincipal AuthUser u, HttpServletResponse res) {
        auth.logoutEverywhere(u.id());
        cookie(res, "", Duration.ZERO);
        return Map.of("message", "Signed out on all devices");
    }

    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal AuthUser u) { return view(auth.get(u.id())); }

    @PostMapping("/change-password")
    public Map<String, String> changePassword(@AuthenticationPrincipal AuthUser u, @Valid @RequestBody PasswordReq r,
                                              HttpServletResponse res) {
        auth.changePassword(u.id(), r.currentPassword(), r.newPassword());
        cookie(res, "", Duration.ZERO);
        return Map.of("message", "Password changed. Please sign in again.");
    }
}
