package com.staffschedule.schedule;

import com.staffschedule.persistence.SchedulePersistenceRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import java.time.Clock;

@ApplicationScoped
public class ScheduleServiceProducer {

  @Inject
  SchedulePersistenceRepository schedulePersistenceRepository;

  @Inject
  CompanyTimeZoneResolver timeZoneResolver;

  @Produces
  @ApplicationScoped
  public ScheduleService scheduleService() {
    ScheduleRepository repository = new PersistentScheduleRepository(
        schedulePersistenceRepository,
        timeZoneResolver
    );
    
    return new ScheduleService(repository, timeZoneResolver, Clock.systemUTC());
  }
}