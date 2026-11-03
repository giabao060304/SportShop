package com.sportshop.common.config;

import com.sportshop.user.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableMethodSecurity // bật @PreAuthorize
@RequiredArgsConstructor
public class SecurityConfig {

        private final JwtAuthenticationFilter jwtFilter;

        @Value("${app.cors.allowed-origins}")
        private String[] allowedOrigins;

        @Bean
        public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                http
                                .csrf(csrf -> csrf.disable()) // dùng JWT nên không cần CSRF
                                .cors(Customizer.withDefaults())
                                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                                .authorizeHttpRequests(auth -> auth
                                                // ---- công khai ----
                                                .requestMatchers("/api/auth/**").permitAll()
                                                .requestMatchers("/swagger-ui.html", "/swagger-ui/**",
                                                                "/v3/api-docs/**")
                                                .permitAll()
                                                .requestMatchers(HttpMethod.GET, "/api/products/**",
                                                                "/api/categories/**",
                                                                "/api/brands/**", "/api/shop-info")
                                                .permitAll()
                                                .requestMatchers("/api/payments/vnpay-return",
                                                                "/api/payments/vnpay-ipn")
                                                .permitAll()
                                                // ---- theo vai trò ----
                                                // ---- theo vai trò ----
                                                .requestMatchers(HttpMethod.GET, "/api/admin/reports/**")
                                                .hasAnyRole("STAFF", "ADMIN") // THÊM
                                                .requestMatchers(HttpMethod.PUT, "/api/staff/orders/*/refunded")
                                                .hasRole("ADMIN") // THÊM
                                                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                                                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                                                .requestMatchers(HttpMethod.GET, "/api/categories", "/api/brands",
                                                                "/api/products/**",
                                                                "/uploads/**")
                                                .permitAll()
                                                .requestMatchers("/api/staff/**").hasAnyRole("STAFF", "ADMIN")
                                                .requestMatchers(HttpMethod.GET, "/api/products/**",
                                                                "/api/categories/**",
                                                                "/api/brands/**", "/api/shop-info", "/uploads/**")
                                                .permitAll()
                                                // ---- còn lại: phải đăng nhập ----
                                                .anyRequest().authenticated())
                                .exceptionHandling(e -> e
                                                .authenticationEntryPoint((req, res, ex) -> {
                                                        res.setStatus(401);
                                                        res.setContentType("application/json;charset=UTF-8");
                                                        res.getWriter()
                                                                        .write("{\"status\":401,\"message\":\"Chưa đăng nhập hoặc token không hợp lệ\"}");
                                                })
                                                .accessDeniedHandler((req, res, ex) -> {
                                                        res.setStatus(403);
                                                        res.setContentType("application/json;charset=UTF-8");
                                                        res.getWriter().write(
                                                                        "{\"status\":403,\"message\":\"Bạn không có quyền\"}");
                                                }))
                                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
                return http.build();
        }

        @Bean
        public CorsConfigurationSource corsConfigurationSource() {
                CorsConfiguration c = new CorsConfiguration();
                c.setAllowedOriginPatterns(List.of(allowedOrigins));
                c.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
                c.setAllowedHeaders(List.of("*"));
                UrlBasedCorsConfigurationSource src = new UrlBasedCorsConfigurationSource();
                src.registerCorsConfiguration("/**", c);
                return src;
        }
}