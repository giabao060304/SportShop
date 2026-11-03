package com.sportshop.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank(message = "Email không được trống") @Email(message = "Email không hợp lệ") String email,

            @NotBlank(message = "Mật khẩu không được trống") @Size(min = 8, max = 72, message = "Mật khẩu từ 8 đến 72 ký tự") String password,

            @NotBlank(message = "Họ tên không được trống") @Size(max = 100) String fullName,

            @Pattern(regexp = "^(0|\\+84)\\d{9}$", message = "Số điện thoại không hợp lệ") String phone) {
    }

    public record LoginRequest(
            @NotBlank(message = "Email không được trống") String email,
            @NotBlank(message = "Mật khẩu không được trống") String password) {
    }

    public record AuthResponse(String token, UserDtos.UserResponse user) {
    }

    public record GoogleLoginRequest(
            @NotBlank(message = "Thiếu idToken") String idToken) {
    }

    public record ForgotPasswordRequest(
            @NotBlank(message = "Email không được trống") @Email(message = "Email không hợp lệ") String email) {
    }

    public record ResetPasswordRequest(
            @NotBlank(message = "Email không được trống") @Email(message = "Email không hợp lệ") String email,

            @NotBlank(message = "Nhập mã OTP") @Pattern(regexp = "^\\d{6}$", message = "OTP gồm 6 chữ số") String otp,

            @NotBlank(message = "Nhập mật khẩu mới") @Size(min = 8, max = 72, message = "Mật khẩu từ 8 đến 72 ký tự") String newPassword) {
    }

    public record MessageResponse(String message) {
    }
}