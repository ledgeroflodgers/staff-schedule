package com.staffschedule.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.staffschedule.persistence.InMemoryObjectStorage;
import com.staffschedule.persistence.JsonCodec;
import com.staffschedule.persistence.PersistenceKeyLayout;
import java.util.List;
import org.junit.jupiter.api.Test;

class UserAccountPersistenceRepositoryTest {

  @Test
  void fallsBackToSeedDataWhenNoPersistedCompanyDataExists() {
    UserAccountPersistenceRepository repository =
        new UserAccountPersistenceRepository(
            new InMemoryObjectStorage(),
            new JsonCodec(),
            new PersistenceKeyLayout(),
            new SeedUserAccountData());

    UserAccount account = repository.findByCompanyAndUsername("acme", "alice").orElseThrow();
    assertEquals("acme", account.company());
    assertEquals("admin", account.role());
  }

  @Test
  void saveAndReloadUsesPersistedTenantScopedData() {
    InMemoryObjectStorage objectStorage = new InMemoryObjectStorage();
    JsonCodec jsonCodec = new JsonCodec();
    PersistenceKeyLayout keyLayout = new PersistenceKeyLayout();
    SeedUserAccountData seedUserAccountData = new SeedUserAccountData();

    UserAccountPersistenceRepository writer =
        new UserAccountPersistenceRepository(objectStorage, jsonCodec, keyLayout, seedUserAccountData);
    writer.saveUsersForCompany(
        "acme",
        List.of(new UserAccount("acme", "new-user", PasswordHasher.hash("pw-1"), "user")));

    UserAccountPersistenceRepository reader =
        new UserAccountPersistenceRepository(objectStorage, jsonCodec, keyLayout, seedUserAccountData);

    assertTrue(reader.findByCompanyAndUsername("acme", "new-user").isPresent());
    assertTrue(reader.findByCompanyAndUsername("globex", "new-user").isEmpty());
  }
}
