package com.sportshop.user.service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.sportshop.common.exception.ApiException;
import com.sportshop.user.dto.AuthDtos.AuthResponse;
import com.sportshop.user.dto.UserDtos.UserResponse;
import com.sportshop.user.entity.Role;
import com.sportshop.user.entity.User;
import com.sportshop.user.repository.UserRepository;
import com.sportshop.user.security.JwtService;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.GeneralSecurityException;
import java.util.List;

@Service
public class GoogleAuthService {

    private final GoogleIdTokenVerifier verifier;
    private final UserRepository userRepository;
    private final JwtService jwtService;

    public GoogleAuthService(@Value("${app.google.client-id}") String clientId,
            UserRepository userRepository,
            JwtService jwtService) {
        // setAudience: chỉ chấp nhận token được cấp cho ĐÚNG Client ID của app mình
        this.verifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(List.of(clientId))
                .build();
        this.userRepository = userRepository;
        this.jwtService = jwtService;
    }

    /**
     * Đăng nhập, nếu chưa có tài khoản thì tự đăng ký.
     *
     * @throws java.io.IOException
     */
    @Transactional
    public AuthResponse login(String idTokenString) {
        GoogleIdToken idToken;
        try {
            idToken = verifier.verify(idTokenString); // trả null nếu chữ ký/hạn/audience sai
        } catch (GeneralSecurityException | IOException | IllegalArgumentException e) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "Không xác thực được với Google");
        }
        if (idToken == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Google token không hợp lệ hoặc đã hết hạn");
        }

        GoogleIdToken.Payload p = idToken.getPayload();
        if (!Boolean.TRUE.equals(p.getEmailVerified())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Email Google chưa được xác minh");
        }

        String googleId = p.getSubject(); // id cố định của tài khoản Google
        String email = p.getEmail().toLowerCase();
        String name = (String) p.get("name");

        // 1) đã từng đăng nhập Google 2) đã có tài khoản cùng email thì liên kết 3)
        // chưa có thì tạo mới
        User user = userRepository.findByGoogleId(googleId)
                .orElseGet(() -> userRepository.findByEmail(email)
                        .map(existing -> {
                            existing.setGoogleId(googleId);
                            return existing;
                        })
                        .orElseGet(() -> userRepository.save(User.builder()
                                .email(email)
                                .googleId(googleId)
                                .fullName(name != null ? name : email)
                                .role(Role.CUSTOMER)
                                .build())));

        if (!user.isEnabled()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Tài khoản đã bị khóa");
        }
        return new AuthResponse(jwtService.generate(user), UserResponse.from(user));
    }
}