package com.staffschedule.api.schedule;

import com.staffschedule.schedule.ScheduleEntry;
import java.util.List;

public record ScheduleWeekResponse(String companyId, String weekStartDate, List<ScheduleEntry> entries, boolean weekLocked) {}
