package com.staffschedule.auth;

import com.staffschedule.api.auth.LoginResponse;
import jakarta.enterprise.context.ApplicationScoped;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

@ApplicationScoped
public class SessionTokenService {

  private static final long TOKEN_TTL_SECONDS = 3600;

  public LoginResponse issue(AuthenticatedUser user) {
    long issuedAt = Instant.now().getEpochSecond();
    long expiresAt = issuedAt + TOKEN_TTL_SECONDS;
    String sessionId = UUID.randomUUID().toString();

    String payload =
        user.company()
            + "|"
            + user.username()
            + "|"
            + user.role()
            + "|"
            + sessionId
            + "|"
            + issuedAt;
    String accessToken =
        "v1."
            + Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8));

    return new LoginResponse(
        accessToken,
        "Bearer",
        TOKEN_TTL_SECONDS,
        issuedAt,
        expiresAt,
        sessionId,
        user.company(),
        user.username(),
        user.role());
  }
}
