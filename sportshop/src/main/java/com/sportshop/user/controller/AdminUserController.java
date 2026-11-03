package com.sportshop.user.controller;

import com.sportshop.common.dto.PageResponse;
import com.sportshop.user.dto.UserDtos.*;
import com.sportshop.user.security.CurrentUser;
import com.sportshop.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

/** URL /api/admin/** đã bị SecurityConfig giới hạn cho ADMIN. */
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserService userService;

    // GET /api/admin/users?keyword=an&page=0&size=10
    @GetMapping
    public PageResponse<UserResponse> search(@RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return userService.search(keyword, page, size);
    }

    @PutMapping("/{id}/status")
    public UserResponse setStatus(@AuthenticationPrincipal CurrentUser admin, @PathVariable Long id,
            @RequestBody StatusRequest req) {
        return userService.setEnabled(id, admin.id(), req.enabled());
    }

    // PUT /api/admin/users/5/role { "role": "STAFF" }
    @PutMapping("/{id}/role")
    public UserResponse setRole(@AuthenticationPrincipal CurrentUser admin, @PathVariable Long id,
            @Valid @RequestBody RoleRequest req) {
        return userService.changeRole(id, admin.id(), req.role());
    }
}