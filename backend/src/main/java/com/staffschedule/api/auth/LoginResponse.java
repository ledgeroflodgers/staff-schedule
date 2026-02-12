package com.staffschedule.api.auth;

public record LoginResponse(
    String accessToken,
    String tokenType,
    long expiresInSeconds,
    long issuedAtEpochSeconds,
    long expiresAtEpochSeconds,
    String sessionId,
    String company,
    String username,
    String role) {}
