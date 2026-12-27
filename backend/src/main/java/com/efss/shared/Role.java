package com.efss.shared;

public enum Role {
    BUYER,
    MERCHANDISER,
    SALES_SUPPORT,
    OPERATIONS,
    ADMIN;

    public boolean isStaff() {
        return this != BUYER;
    }

    public static Role fromString(String value) {
        if (value == null || value.isBlank()) {
            return BUYER;
        }
        String normalized = value.trim().toUpperCase();
        if ("USER".equals(normalized)) {
            return BUYER;
        }
        return Role.valueOf(normalized);
    }
}
