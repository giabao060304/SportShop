package com.sportshop.user.service;

import com.sportshop.common.exception.ApiException;
import com.sportshop.common.exception.BusinessException;
import com.sportshop.common.exception.ConflictException;
import com.sportshop.user.dto.AuthDtos.*;
import com.sportshop.user.dto.UserDtos.UserResponse;
import com.sportshop.user.entity.Role;
import com.sportshop.user.entity.User;
import com.sportshop.user.repository.UserRepository;
import com.sportshop.user.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email đã được đăng ký");
        }

        User user = User.builder()
                .email(email)
                .password(passwordEncoder.encode(req.password())) // mã hóa trước khi lưu
                .fullName(req.fullName().trim())
                .phone(req.phone())
                .role(Role.CUSTOMER) // đăng ký công khai luôn là khách
                .build();
        userRepository.save(user);

        return new AuthResponse(jwtService.generate(user), UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        String email = req.email().trim().toLowerCase();

        // Sai email hay sai mật khẩu đều báo chung một câu, không để lộ email nào tồn
        // tại
        User user = userRepository.findByEmail(email)
                .filter(u -> passwordEncoder.matches(req.password(), u.getPassword()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Email hoặc mật khẩu không đúng"));
        if (user.getPassword() != null
                && !passwordEncoder.matches(req.password(), user.getPassword())) {
            throw new BusinessException("Mật khẩu cũ không đúng");
        }
        if (!user.isEnabled()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Tài khoản đã bị khóa");
        }

        return new AuthResponse(jwtService.generate(user), UserResponse.from(user));
    }
}