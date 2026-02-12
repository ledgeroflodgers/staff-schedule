package com.staffschedule.schedule;

import com.staffschedule.persistence.SchedulePersistenceRepository;
import com.staffschedule.persistence.UserScheduleDocument;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@ApplicationScoped
public class PersistentScheduleRepository implements ScheduleRepository {

  private final SchedulePersistenceRepository schedulePersistenceRepository;
  private final CompanyTimeZoneResolver timeZoneResolver;

  @Inject
  public PersistentScheduleRepository(
      SchedulePersistenceRepository schedulePersistenceRepository,
      CompanyTimeZoneResolver timeZoneResolver) {
    this.schedulePersistenceRepository = schedulePersistenceRepository;
    this.timeZoneResolver = timeZoneResolver;
  }

  @Override
  public List<ScheduleEntry> findByCompanyAndWeek(String companyId, LocalDate weekStartDate) {
    // Note: For a full implementation, we'd need to list all users in the company
    // For now, return empty list - this would need a company users index
    return new ArrayList<>();
  }

  @Override
  public ScheduleEntry save(String companyId, String userId, LocalDate weekStartDate, int hours) {
    Optional<UserScheduleDocument> existing = schedulePersistenceRepository
        .findByCompanyAndUsername(companyId, userId);
    
    Map<String, Integer> minutesByDate = existing
        .map(UserScheduleDocument::minutesByIsoDate)
        .orElse(new HashMap<>());
    
    // Convert hours to minutes and store under the week start date
    minutesByDate.put(weekStartDate.toString(), hours * 60);
    
    UserScheduleDocument updatedDocument = new UserScheduleDocument(minutesByDate);
    schedulePersistenceRepository.saveByCompanyAndUsername(companyId, userId, updatedDocument);
    
    return new ScheduleEntry(companyId, userId, weekStartDate.toString(), hours);
  }
}