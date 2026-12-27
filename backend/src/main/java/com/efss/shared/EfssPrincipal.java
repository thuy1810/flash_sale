package com.efss.shared;

import java.security.Principal;

public record EfssPrincipal(Long userId, String email, Role role, String fullName) implements Principal {
    @Override
    public String getName() {
        return email;
    }
}
