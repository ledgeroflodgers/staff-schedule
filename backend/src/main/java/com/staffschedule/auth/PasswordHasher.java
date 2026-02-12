package com.staffschedule.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class PasswordHasher {

  private PasswordHasher() {}

  public static String hash(String value) {
    if (value == null) {
      return "";
    }

    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] hashed = digest.digest(value.getBytes(StandardCharsets.UTF_8));
      return toHex(hashed);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 algorithm unavailable", e);
    }
  }

  public static boolean matches(String rawPassword, String expectedHash) {
    if (rawPassword == null || expectedHash == null || expectedHash.isBlank()) {
      return false;
    }
    byte[] provided = hash(rawPassword).getBytes(StandardCharsets.UTF_8);
    byte[] expected = expectedHash.getBytes(StandardCharsets.UTF_8);
    return MessageDigest.isEqual(provided, expected);
  }

  private static String toHex(byte[] data) {
    StringBuilder builder = new StringBuilder(data.length * 2);
    for (byte b : data) {
      builder.append(String.format("%02x", b));
    }
    return builder.toString();
  }
}
