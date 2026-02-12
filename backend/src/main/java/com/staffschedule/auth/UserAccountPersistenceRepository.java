package com.staffschedule.auth;

import com.staffschedule.persistence.JsonCodec;
import com.staffschedule.persistence.ObjectStorage;
import com.staffschedule.persistence.PersistenceKeyLayout;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@ApplicationScoped
public class UserAccountPersistenceRepository {

  private final ObjectStorage objectStorage;
  private final JsonCodec jsonCodec;
  private final PersistenceKeyLayout keyLayout;
  private final SeedUserAccountData seedUserAccountData;

  public UserAccountPersistenceRepository(
      ObjectStorage objectStorage,
      JsonCodec jsonCodec,
      PersistenceKeyLayout keyLayout,
      SeedUserAccountData seedUserAccountData) {
    this.objectStorage = objectStorage;
    this.jsonCodec = jsonCodec;
    this.keyLayout = keyLayout;
    this.seedUserAccountData = seedUserAccountData;
  }

  public Optional<UserAccount> findByCompanyAndUsername(String companyId, String username) {
    if (companyId == null || companyId.isBlank() || username == null || username.isBlank()) {
      return Optional.empty();
    }

    String normalizedCompanyId = normalized(companyId);
    String normalizedUsername = normalized(username);

    List<UserAccount> users = usersForCompany(normalizedCompanyId);
    return users.stream()
        .filter(user -> normalized(user.username()).equals(normalizedUsername))
        .findFirst();
  }

  public void saveUsersForCompany(String companyId, List<UserAccount> users) {
    String normalizedCompanyId = normalized(companyId);
    UserAccountDocument document =
        new UserAccountDocument(
            users.stream()
                .map(user -> new PersistedUserAccount(normalized(user.username()), user.passwordHash(), user.role()))
                .toArray(PersistedUserAccount[]::new));
    objectStorage.write(keyLayout.usersKey(normalizedCompanyId), jsonCodec.encode(document));
  }

  public void saveUsersForCompanyWithVersionCheck(String companyId, List<UserAccount> users, String expectedVersion) {
    String normalizedCompanyId = normalized(companyId);
    UserAccountDocument document =
        new UserAccountDocument(
            users.stream()
                .map(user -> new PersistedUserAccount(normalized(user.username()), user.passwordHash(), user.role()))
                .toArray(PersistedUserAccount[]::new));
    objectStorage.writeWithVersion(keyLayout.usersKey(normalizedCompanyId), jsonCodec.encode(document), expectedVersion);
  }

  public Optional<ObjectStorage.ObjectVersion> findUsersForCompanyWithVersion(String companyId) {
    if (companyId == null || companyId.isBlank()) {
      return Optional.empty();
    }
    String normalizedCompanyId = normalized(companyId);
    return objectStorage.readWithVersion(keyLayout.usersKey(normalizedCompanyId));
  }

  private List<UserAccount> usersForCompany(String normalizedCompanyId) {
    String key = keyLayout.usersKey(normalizedCompanyId);
    return objectStorage
        .read(key)
        .map(payload -> jsonCodec.decode(payload, UserAccountDocument.class))
        .map(
            document ->
                Arrays.stream(document.users())
                    .map(
                        user ->
                            new UserAccount(
                                normalizedCompanyId,
                                normalized(user.username()),
                                user.passwordHash(),
                                user.role()))
                    .toList())
        .orElseGet(() -> seedUserAccountData.usersForCompany(normalizedCompanyId));
  }

  private static String normalized(String rawValue) {
    return rawValue.trim().toLowerCase(Locale.ROOT);
  }

  public record UserAccountDocument(PersistedUserAccount[] users) {}

  public record PersistedUserAccount(String username, String passwordHash, String role) {}
}
