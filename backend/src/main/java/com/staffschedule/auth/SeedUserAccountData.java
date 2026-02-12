package com.staffschedule.auth;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Locale;

@ApplicationScoped
public class SeedUserAccountData {

  public List<UserAccount> usersForCompany(String companyId) {
    if (companyId == null) {
      return List.of();
    }

    return switch (companyId.trim().toLowerCase(Locale.ROOT)) {
      case "acme" ->
          List.of(
              new UserAccount("acme", "alice", PasswordHasher.hash("alice-pass"), "admin"),
              new UserAccount("acme", "bob", PasswordHasher.hash("bob-pass"), "user"));
      case "globex" ->
          List.of(new UserAccount("globex", "alice", PasswordHasher.hash("globex-pass"), "user"));
      default -> List.of();
    };
  }
}
