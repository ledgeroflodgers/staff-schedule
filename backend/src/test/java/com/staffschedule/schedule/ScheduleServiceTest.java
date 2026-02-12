package com.staffschedule.schedule;

import static org.junit.jupiter.api.Assertions.assertThrows;

import com.staffschedule.security.AuthContext;
import com.staffschedule.security.AuthRole;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ScheduleServiceTest {

  @Test
  void priorWeekIsLockedAtSunday235959CompanyLocal() {
    ZoneId companyZone = ZoneId.of("America/New_York");
    LocalDate priorWeekStart = LocalDate.of(2026, 2, 2);
    Instant lockMoment =
        priorWeekStart.plusDays(6).atTime(23, 59, 59).atZone(companyZone).toInstant();

    ScheduleService service =
        new ScheduleService(
            new InMemoryScheduleRepository(),
            new TestCompanyTimeZoneResolver(Map.of("acme", companyZone)),
            Clock.fixed(lockMoment, ZoneOffset.UTC));

    assertThrows(
        WeekLockedException.class,
        () ->
            service.updateOwnSchedule(
                "acme",
                "alice",
                priorWeekStart,
                8,
                new AuthContext("acme", "alice", AuthRole.USER)));
  }

  @Test
  void currentWeekIsUnlockedBeforeSunday235959CompanyLocal() {
    ZoneId companyZone = ZoneId.of("America/New_York");
    LocalDate currentWeekStart = LocalDate.of(2026, 2, 2);
    Instant beforeLockMoment =
        currentWeekStart.plusDays(6).atTime(23, 59, 58).atZone(companyZone).toInstant();

    ScheduleService service =
        new ScheduleService(
            new InMemoryScheduleRepository(),
            new TestCompanyTimeZoneResolver(Map.of("acme", companyZone)),
            Clock.fixed(beforeLockMoment, ZoneOffset.UTC));

    // Should not throw exception
    service.updateOwnSchedule(
        "acme",
        "alice",
        currentWeekStart,
        8,
        new AuthContext("acme", "alice", AuthRole.USER));
  }

  @Test
  void lockedStateDetectionWorks() {
    ZoneId companyZone = ZoneId.of("America/New_York");
    LocalDate priorWeekStart = LocalDate.of(2026, 2, 2);
    Instant lockMoment =
        priorWeekStart.plusDays(6).atTime(23, 59, 59).atZone(companyZone).toInstant();

    ScheduleService service =
        new ScheduleService(
            new InMemoryScheduleRepository(),
            new TestCompanyTimeZoneResolver(Map.of("acme", companyZone)),
            Clock.fixed(lockMoment, ZoneOffset.UTC));

    // Should be locked at the exact moment
    assert service.isLockedForCompany("acme", priorWeekStart);

    Instant justBeforeLock =
        priorWeekStart.plusDays(6).atTime(23, 59, 58).atZone(companyZone).toInstant();
    ScheduleService serviceBefore =
        new ScheduleService(
            new InMemoryScheduleRepository(),
            new TestCompanyTimeZoneResolver(Map.of("acme", companyZone)),
            Clock.fixed(justBeforeLock, ZoneOffset.UTC));

    // Should not be locked just before the cutoff
    assert !serviceBefore.isLockedForCompany("acme", priorWeekStart);
  }

  private static final class TestCompanyTimeZoneResolver implements CompanyTimeZoneResolver {
    private final Map<String, ZoneId> zones;

    private TestCompanyTimeZoneResolver(Map<String, ZoneId> zones) {
      this.zones = zones;
    }

    @Override
    public ZoneId resolve(String companyId) {
      return zones.getOrDefault(companyId, ZoneOffset.UTC);
    }
  }
}
