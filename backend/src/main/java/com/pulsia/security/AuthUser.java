package com.pulsia.security;

import java.time.Instant;

/** Usuario autenticado extraído del JWT. Se inyecta con @AuthenticationPrincipal. */
public record AuthUser(Long id, String email, Instant issuedAt) {}
