package com.staffschedule.auth;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

@ApplicationScoped
public class AuthService {

  private final CredentialStore credentialStore;

  public AuthService(CredentialStore credentialStore) {
    this.credentialStore = credentialStore;
  }

  public Optional<AuthenticatedUser> authenticate(String company, String username, String password) {
    if (isBlank(company) || isBlank(username) || isBlank(password)) {
      return Optional.empty();
    }

    return credentialStore
        .findByCompanyAndUsername(company, username)
        .filter(account -> PasswordHasher.matches(password, account.passwordHash()))
        .map(account -> new AuthenticatedUser(account.company(), account.username(), account.role()));
  }

  private boolean isBlank(String value) {
    return value == null || value.isBlank();
  }
}
