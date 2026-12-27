package com.efss.user.internal.controller;

import com.efss.shared.EfssPrincipal;
import com.efss.user.UserDto;
import com.efss.user.internal.dto.AuthDtos.*;
import com.efss.user.internal.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/admin/users", "/admin/users"})
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {
    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<UserDto> listUsers() {
        return userService.findAll();
    }

    @PostMapping
    public UserDto createUser(@AuthenticationPrincipal EfssPrincipal admin, @Valid @RequestBody AdminCreateUserRequest req) {
        return userService.adminCreateUser(admin.userId(), req);
    }

    @PatchMapping("/{id}")
    public UserDto updateUser(
            @AuthenticationPrincipal EfssPrincipal admin,
            @PathVariable Long id,
            @Valid @RequestBody AdminUpdateUserRequest req
    ) {
        return userService.adminUpdateUser(admin.userId(), id, req);
    }

    @PatchMapping("/{id}/unlock")
    public UserDto unlockUser(@AuthenticationPrincipal EfssPrincipal admin, @PathVariable Long id) {
        return userService.adminUnlockUser(admin.userId(), id);
    }
}
