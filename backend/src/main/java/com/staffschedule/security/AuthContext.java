package com.staffschedule.security;

public record AuthContext(String companyId, String userId, AuthRole role) {}
