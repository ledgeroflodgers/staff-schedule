package com.staffschedule.schedule;

import java.time.LocalDate;
import java.util.List;

public interface ScheduleRepository {
  List<ScheduleEntry> findByCompanyAndWeek(String companyId, LocalDate weekStartDate);

  ScheduleEntry save(String companyId, String userId, LocalDate weekStartDate, int hours);
}
