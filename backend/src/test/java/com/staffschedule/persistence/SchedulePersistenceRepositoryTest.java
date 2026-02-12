package com.staffschedule.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class SchedulePersistenceRepositoryTest {

  @Test
  void saveAndReloadScheduleRoundTripsByTenantAndUserPartition() {
    InMemoryObjectStorage objectStorage = new InMemoryObjectStorage();
    JsonCodec jsonCodec = new JsonCodec();
    PersistenceKeyLayout keyLayout = new PersistenceKeyLayout();

    SchedulePersistenceRepository writer =
        new SchedulePersistenceRepository(objectStorage, jsonCodec, keyLayout);
    writer.saveByCompanyAndUsername(
        "acme", "alice", new UserScheduleDocument(Map.of("2026-02-09", 480)));

    SchedulePersistenceRepository reader =
        new SchedulePersistenceRepository(objectStorage, jsonCodec, keyLayout);

    UserScheduleDocument persisted = reader.findByCompanyAndUsername("acme", "alice").orElseThrow();
    assertEquals(480, persisted.minutesByIsoDate().get("2026-02-09"));
    assertTrue(reader.findByCompanyAndUsername("globex", "alice").isEmpty());
  }
}
