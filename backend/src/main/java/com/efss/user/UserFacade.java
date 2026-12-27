package com.efss.user;

import com.efss.shared.Role;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface UserFacade {
    Optional<UserDto> findById(Long id);
    Optional<UserDto> findByEmail(String email);
    Map<Long, UserDto> findAllAsMap();
    List<UserDto> findAll();
    long countUsers();
    UserDto ensureSeedUser(String email, String rawPassword, String fullName, Role role, boolean twoFactorEnabled);
}
