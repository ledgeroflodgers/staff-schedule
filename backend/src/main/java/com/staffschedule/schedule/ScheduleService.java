package com.staffschedule.schedule;

import com.staffschedule.security.AuthContext;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

public class ScheduleService {

  private final ScheduleRepository scheduleRepository;
  private final CompanyTimeZoneResolver companyTimeZoneResolver;
  private final Clock clock;

  public ScheduleService(
      ScheduleRepository scheduleRepository, CompanyTimeZoneResolver companyTimeZoneResolver, Clock clock) {
    this.scheduleRepository = scheduleRepository;
    this.companyTimeZoneResolver = companyTimeZoneResolver;
    this.clock = clock;
  }

  public List<ScheduleEntry> viewCompanySchedule(String companyId, LocalDate weekStartDate) {
    return scheduleRepository.findByCompanyAndWeek(companyId, weekStartDate);
  }

  public ScheduleEntry updateOwnSchedule(
      String companyId, String targetUserId, LocalDate weekStartDate, int hours, AuthContext authContext) {
    if (!authContext.userId().equals(targetUserId)) {
      throw new ScheduleAccessDeniedException("Users can edit only their own schedule");
    }

    if (isLockedForCompany(companyId, weekStartDate)) {
      throw new WeekLockedException("Prior-week schedule is locked");
    }

    return scheduleRepository.save(companyId, targetUserId, weekStartDate, hours);
  }

  public boolean isLockedForCompany(String companyId, LocalDate weekStartDate) {
    ZoneId companyZone = companyTimeZoneResolver.resolve(companyId);
    Instant lockAt =
        weekStartDate.plusDays(6).atTime(LocalTime.of(23, 59, 59)).atZone(companyZone).toInstant();
    return !clock.instant().isBefore(lockAt);
  }
}
