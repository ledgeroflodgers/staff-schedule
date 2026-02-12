package com.staffschedule.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.Locale;

@ApplicationScoped
public class PersistenceKeyLayout {

  public String usersKey(String companyId) {
    return "companies/" + normalized(companyId) + "/users.json";
  }

  public String scheduleKey(String companyId, String username) {
    return "companies/" + normalized(companyId) + "/schedules/" + normalized(username) + ".json";
  }

  private String normalized(String rawValue) {
    if (rawValue == null || rawValue.isBlank()) {
      throw new IllegalArgumentException("Partition key segment cannot be blank");
    }
    return rawValue.trim().toLowerCase(Locale.ROOT);
  }
}
