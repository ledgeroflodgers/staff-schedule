package com.staffschedule.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class PersistenceKeyLayoutTest {

  private final PersistenceKeyLayout keyLayout = new PersistenceKeyLayout();

  @Test
  void usersKeyNormalizesTenantPartition() {
    assertEquals("companies/acme/users.json", keyLayout.usersKey("  ACME "));
  }

  @Test
  void scheduleKeyNormalizesTenantAndUsernamePartition() {
    assertEquals("companies/acme/schedules/alice.json", keyLayout.scheduleKey(" AcMe ", " Alice "));
  }

  @Test
  void blankPartitionSegmentIsRejected() {
    assertThrows(IllegalArgumentException.class, () -> keyLayout.usersKey(" "));
    assertThrows(IllegalArgumentException.class, () -> keyLayout.scheduleKey("acme", ""));
  }
}
