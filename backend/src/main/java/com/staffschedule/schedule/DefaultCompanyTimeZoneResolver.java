package com.staffschedule.schedule;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.ZoneId;
import java.time.ZoneOffset;

@ApplicationScoped
public class DefaultCompanyTimeZoneResolver implements CompanyTimeZoneResolver {
  @Override
  public ZoneId resolve(String companyId) {
    return ZoneOffset.UTC;
  }
}
