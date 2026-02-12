package com.staffschedule.auth;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

@ApplicationScoped
public class CredentialStore {

  private final UserAccountPersistenceRepository userAccountPersistenceRepository;

  public CredentialStore(UserAccountPersistenceRepository userAccountPersistenceRepository) {
    this.userAccountPersistenceRepository = userAccountPersistenceRepository;
  }

  public Optional<UserAccount> findByCompanyAndUsername(String company, String username) {
    return userAccountPersistenceRepository.findByCompanyAndUsername(company, username);
  }
}
