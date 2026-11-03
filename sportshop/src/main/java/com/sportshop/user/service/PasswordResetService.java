package com.sportshop.user.service;

import com.sportshop.common.exception.BusinessException;
import com.sportshop.user.dto.AuthDtos.ResetPasswordRequest;
import com.sportshop.user.entity.PasswordResetOtp;
import com.sportshop.user.repository.PasswordResetOtpRepository;
import com.sportshop.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final int OTP_MINUTES = 5;
    private static final int MAX_ATTEMPTS = 5;
    private static final int RESEND_SECONDS = 60;
    private static final String INVALID_MSG = "Mã OTP không đúng hoặc đã hết hạn";

    private final UserRepository userRepository;
    private final PasswordResetOtpRepository otpRepository;
    private final PasswordEncoder passwordEncoder;
    private final MailService mailService;

    private final SecureRandom random = new SecureRandom(); // dùng SecureRandom, không dùng Random

    /**
     * Bước 1: yêu cầu OTP. Controller luôn trả cùng một thông báo dù email có tồn
     * tại hay không,
     * để kẻ xấu không dò được email nào đã đăng ký.
     */
    @Transactional
    public void requestOtp(String rawEmail) {
        String email = rawEmail.trim().toLowerCase();

        var user = userRepository.findByEmail(email);
        if (user.isEmpty() || !user.get().isEnabled()) {
            return; // im lặng
        }

        // Chặn gửi dồn dập: chưa quá 60 giây kể từ mã trước thì bỏ qua
        boolean tooSoon = otpRepository.findFirstByEmailOrderByCreatedAtDesc(email)
                .map(last -> last.getCreatedAt().isAfter(LocalDateTime.now().minusSeconds(RESEND_SECONDS)))
                .orElse(false);
        if (tooSoon)
            return;

        otpRepository.invalidateAll(email); // mã cũ hết tác dụng

        String otp = String.format("%06d", random.nextInt(1_000_000)); // 000000 - 999999
        otpRepository.save(PasswordResetOtp.builder()
                .email(email)
                .otpHash(passwordEncoder.encode(otp)) // chỉ lưu bản mã hóa
                .expiresAt(LocalDateTime.now().plusMinutes(OTP_MINUTES))
                .build());

        mailService.sendOtp(email, otp);
    }

    /**
     * Bước 2: nhập OTP + mật khẩu mới.
     * noRollbackFor: khi nhập sai ta ném BusinessException, nhưng VẪN phải lưu việc
     * tăng "attempts".
     * Nếu không có dòng này, transaction rollback và kẻ xấu thử OTP vô hạn lần.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public void resetPassword(ResetPasswordRequest req) {
        String email = req.email().trim().toLowerCase();

        PasswordResetOtp otp = otpRepository.findFirstByEmailAndUsedFalseOrderByCreatedAtDesc(email)
                .orElseThrow(() -> new BusinessException(INVALID_MSG));

        if (otp.getExpiresAt().isBefore(LocalDateTime.now()) || otp.getAttempts() >= MAX_ATTEMPTS) {
            otp.setUsed(true); // hết hạn hoặc sai quá nhiều: hủy
            throw new BusinessException(INVALID_MSG);
        }

        if (!passwordEncoder.matches(req.otp(), otp.getOtpHash())) {
            otp.setAttempts(otp.getAttempts() + 1);
            throw new BusinessException(INVALID_MSG);
        }

        var user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException(INVALID_MSG));
        user.setPassword(passwordEncoder.encode(req.newPassword()));
        otp.setUsed(true); // mỗi mã chỉ dùng 1 lần
    }
}