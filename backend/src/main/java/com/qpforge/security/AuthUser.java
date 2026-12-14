package com.qpforge.security;

/** The signed-in user, taken from a verified access token. */
public record AuthUser(Long id, String email, String role) {}
