package com.staffschedule.security;

import java.util.Locale;
import java.util.Optional;

public enum AuthRole {
  ADMIN,
  USER;

  public static Optional<AuthRole> fromValue(String rawValue) {
    if (rawValue == null || rawValue.isBlank()) {
      return Optional.empty();
    }

    try {
      return Optional.of(AuthRole.valueOf(rawValue.trim().toUpperCase(Locale.ROOT)));
    } catch (IllegalArgumentException ex) {
      return Optional.empty();
    }
  }
}
