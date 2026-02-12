package com.staffschedule.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.Locale;
import java.util.Optional;

@ApplicationScoped
public class SchedulePersistenceRepository {

  private final ObjectStorage objectStorage;
  private final JsonCodec jsonCodec;
  private final PersistenceKeyLayout keyLayout;

  public SchedulePersistenceRepository(
      ObjectStorage objectStorage, JsonCodec jsonCodec, PersistenceKeyLayout keyLayout) {
    this.objectStorage = objectStorage;
    this.jsonCodec = jsonCodec;
    this.keyLayout = keyLayout;
  }

  public Optional<UserScheduleDocument> findByCompanyAndUsername(String companyId, String username) {
    if (companyId == null || companyId.isBlank() || username == null || username.isBlank()) {
      return Optional.empty();
    }
    return objectStorage
        .read(keyLayout.scheduleKey(normalized(companyId), normalized(username)))
        .map(payload -> jsonCodec.decode(payload, UserScheduleDocument.class));
  }

  public void saveByCompanyAndUsername(
      String companyId, String username, UserScheduleDocument userScheduleDocument) {
    objectStorage.write(
        keyLayout.scheduleKey(normalized(companyId), normalized(username)),
        jsonCodec.encode(userScheduleDocument));
  }

  public void saveByCompanyAndUsernameWithVersionCheck(
      String companyId, String username, UserScheduleDocument userScheduleDocument, String expectedVersion) {
    objectStorage.writeWithVersion(
        keyLayout.scheduleKey(normalized(companyId), normalized(username)),
        jsonCodec.encode(userScheduleDocument),
        expectedVersion);
  }

  public Optional<ObjectStorage.ObjectVersion> findByCompanyAndUsernameWithVersion(String companyId, String username) {
    if (companyId == null || companyId.isBlank() || username == null || username.isBlank()) {
      return Optional.empty();
    }
    return objectStorage.readWithVersion(
        keyLayout.scheduleKey(normalized(companyId), normalized(username)));
  }

  private static String normalized(String rawValue) {
    return rawValue.trim().toLowerCase(Locale.ROOT);
  }
}
