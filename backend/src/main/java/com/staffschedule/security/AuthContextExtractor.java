package com.staffschedule.security;

import jakarta.ws.rs.core.MultivaluedMap;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;

public final class AuthContextExtractor {

  private static final String AUTHORIZATION_HEADER = "Authorization";
  private static final String ACCESS_TOKEN_PREFIX = "v1.";
  private static final String BEARER_PREFIX = "Bearer ";
  private static final int TOKEN_PART_COUNT = 5;
  private static final int COMPANY_PART_INDEX = 0;
  private static final int USERNAME_PART_INDEX = 1;
  private static final int ROLE_PART_INDEX = 2;

  private AuthContextExtractor() {}

  public static Optional<AuthContext> fromHeaders(MultivaluedMap<String, String> headers) {
    if (headers == null) {
      return Optional.empty();
    }

    String authorization = normalized(headers.getFirst(AUTHORIZATION_HEADER));
    if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
      return Optional.empty();
    }

    String accessToken = normalized(authorization.substring(BEARER_PREFIX.length()));
    if (accessToken == null || !accessToken.startsWith(ACCESS_TOKEN_PREFIX)) {
      return Optional.empty();
    }

    String encodedPayload = normalized(accessToken.substring(ACCESS_TOKEN_PREFIX.length()));
    if (encodedPayload == null) {
      return Optional.empty();
    }

    String decodedPayload;
    try {
      decodedPayload = new String(Base64.getUrlDecoder().decode(encodedPayload), StandardCharsets.UTF_8);
    } catch (IllegalArgumentException ex) {
      return Optional.empty();
    }

    String[] tokenParts = decodedPayload.split("\\|", -1);
    if (tokenParts.length != TOKEN_PART_COUNT) {
      return Optional.empty();
    }

    String company = normalized(tokenParts[COMPANY_PART_INDEX]);
    String username = normalized(tokenParts[USERNAME_PART_INDEX]);
    String roleRaw = normalized(tokenParts[ROLE_PART_INDEX]);
    if (company == null || username == null || roleRaw == null) {
      return Optional.empty();
    }

    return AuthRole.fromValue(roleRaw).map(role -> new AuthContext(company, username, role));
  }

  private static String normalized(String value) {
    if (value == null) {
      return null;
    }

    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
