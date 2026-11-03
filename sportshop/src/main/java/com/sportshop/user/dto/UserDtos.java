package com.sportshop.user.dto;

import com.sportshop.user.entity.Role;
import com.sportshop.user.entity.User;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class UserDtos {

        private UserDtos() {
        }

        // Dữ liệu trả về: KHÔNG có password
        public record UserResponse(Long id, String email, String fullName, String phone,
                        Role role, boolean enabled) {
                public static UserResponse from(User u) {
                        return new UserResponse(u.getId(), u.getEmail(), u.getFullName(),
                                        u.getPhone(), u.getRole(), u.isEnabled());
                }
        }

        public record UpdateProfileRequest(
                        @NotBlank(message = "Họ tên không được trống") @Size(max = 100) String fullName,

                        @Pattern(regexp = "^(0|\\+84)\\d{9}$", message = "Số điện thoại không hợp lệ") String phone) {
        }

        public record RoleRequest(@NotNull(message = "Chọn vai trò") Role role) {
        }

        public record ChangePasswordRequest(
                        @NotBlank(message = "Nhập mật khẩu cũ") String oldPassword,

                        @NotBlank(message = "Nhập mật khẩu mới") @Size(min = 8, max = 72, message = "Mật khẩu mới từ 8 đến 72 ký tự") String newPassword) {
        }

        public record StatusRequest(boolean enabled) {
        }
}