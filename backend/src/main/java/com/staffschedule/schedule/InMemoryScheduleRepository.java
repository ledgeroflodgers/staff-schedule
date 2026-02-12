package com.staffschedule.schedule;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryScheduleRepository implements ScheduleRepository {

  private final Map<String, Integer> entries = new ConcurrentHashMap<>();

  @Override
  public List<ScheduleEntry> findByCompanyAndWeek(String companyId, LocalDate weekStartDate) {
    String normalizedCompany = normalize(companyId);
    String normalizedWeek = weekStartDate.toString();
    List<ScheduleEntry> result = new ArrayList<>();

    entries.forEach(
        (key, hours) -> {
          String[] parts = key.split("\\|", -1);
          if (parts.length != 3) {
            return;
          }
          if (!normalizedCompany.equals(parts[0]) || !normalizedWeek.equals(parts[1])) {
            return;
          }
          result.add(new ScheduleEntry(parts[0], parts[2], parts[1], hours));
        });

    result.sort(Comparator.comparing(ScheduleEntry::userId));
    return result;
  }

  @Override
  public ScheduleEntry save(String companyId, String userId, LocalDate weekStartDate, int hours) {
    String normalizedCompany = normalize(companyId);
    String normalizedUser = normalize(userId);
    String week = weekStartDate.toString();
    entries.put(key(normalizedCompany, week, normalizedUser), hours);
    return new ScheduleEntry(normalizedCompany, normalizedUser, week, hours);
  }

  private static String key(String companyId, String weekStartDate, String userId) {
    return companyId + "|" + weekStartDate + "|" + userId;
  }

  private static String normalize(String value) {
    return value == null ? "" : value.trim().toLowerCase();
  }
}
