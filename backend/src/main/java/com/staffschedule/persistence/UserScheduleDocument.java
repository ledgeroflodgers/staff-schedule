package com.staffschedule.persistence;

import java.util.Map;

public record UserScheduleDocument(Map<String, Integer> minutesByIsoDate) {}
