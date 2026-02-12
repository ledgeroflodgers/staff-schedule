package com.staffschedule.schedule;

public record ScheduleEntry(String companyId, String userId, String weekStartDate, int hours) {}
