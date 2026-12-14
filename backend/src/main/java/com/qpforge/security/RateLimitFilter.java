package com.qpforge.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Sliding one-minute window per IP address. Stricter for sign-in and for the (paid) AI endpoints. */
public class RateLimitFilter extends OncePerRequestFilter {
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String path = req.getRequestURI();
        String bucket;
        int limit;
        if (path.equals("/api/auth/login") || path.equals("/api/auth/register")) { bucket = "auth"; limit = 10; }
        else if (path.startsWith("/api/ai/") || path.equals("/api/papers/generate")) { bucket = "ai"; limit = 12; }
        else if (path.startsWith("/api/")) { bucket = "api"; limit = 300; }
        else { chain.doFilter(req, res); return; }

        long now = System.currentTimeMillis();
        if (hits.size() > 20_000)
            hits.entrySet().removeIf(e -> {
                Deque<Long> d = e.getValue();
                synchronized (d) { return d.isEmpty() || now - d.peekLast() > 60_000; }
            });
        Deque<Long> q = hits.computeIfAbsent(bucket + ":" + req.getRemoteAddr(), k -> new ArrayDeque<>());
        boolean blocked;
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() > 60_000) q.pollFirst();
            blocked = q.size() >= limit;
            if (!blocked) q.addLast(now);
        }
        if (blocked) {
            res.setStatus(429);
            res.setHeader("Retry-After", "60");
            res.setContentType("application/json");
            res.getWriter().write("{\"message\":\"Too many requests. Please wait a minute and try again.\"}");
            return;
        }
        chain.doFilter(req, res);
    }
}
