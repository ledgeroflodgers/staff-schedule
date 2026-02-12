package com.staffschedule.schedule;

import java.time.ZoneId;

public interface CompanyTimeZoneResolver {
  ZoneId resolve(String companyId);
}
