package com.sportshop.user.security;

import com.sportshop.user.repository.UserRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Chạy trước mỗi request: đọc header "Authorization: Bearer <token>" và xác
 * thực.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserRepository userRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");

        if (header != null && header.startsWith("Bearer ")) {
            try {
                Long userId = jwtService.getUserId(header.substring(7));

                // Đọc user từ DB mỗi request: tài khoản bị khóa hoặc đổi vai trò có hiệu lực
                // ngay
                userRepository.findById(userId)
                        .filter(u -> u.isEnabled())
                        .ifPresent(u -> {
                            CurrentUser principal = new CurrentUser(u.getId(), u.getEmail(), u.getRole());
                            var auth = new UsernamePasswordAuthenticationToken(
                                    principal, null,
                                    List.of(new SimpleGrantedAuthority("ROLE_" + u.getRole().name())));
                            SecurityContextHolder.getContext().setAuthentication(auth);
                        });
            } catch (JwtException | IllegalArgumentException e) {
                // token sai/hết hạn: bỏ qua, request sẽ bị chặn 401 nếu URL yêu cầu đăng nhập
            }
        }
        chain.doFilter(request, response);
    }
}