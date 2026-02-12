package com.staffschedule.auth;

public record UserAccount(String company, String username, String passwordHash, String role) {}
