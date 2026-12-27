package com.efss.user;

import com.efss.shared.Role;
import java.time.Instant;

public record UserDto(
        Long id,
        String email,
        String fullName,
        String name,
        Role role,
        boolean twoFactorEnabled,
        boolean isActive,
        int failedLoginAttempts,
        Instant lockedUntil,
        Instant createdAt
) {}
