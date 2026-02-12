package com.staffschedule.schedule;

public class WeekLockedException extends RuntimeException {
  public WeekLockedException(String message) {
    super(message);
  }
}
