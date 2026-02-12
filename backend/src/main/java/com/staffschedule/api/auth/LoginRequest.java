package com.staffschedule.api.auth;

public record LoginRequest(String company, String username, String password) {}
