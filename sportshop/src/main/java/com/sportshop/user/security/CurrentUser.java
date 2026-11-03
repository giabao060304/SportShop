package com.sportshop.user.security;

import com.sportshop.user.entity.Role;

/**
 * Thông tin người đang đăng nhập, lấy trong controller
 * bằng @AuthenticationPrincipal.
 */
public record CurrentUser(Long id, String email, Role role) {
}