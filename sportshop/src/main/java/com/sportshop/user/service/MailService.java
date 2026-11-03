package com.sportshop.user.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class MailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String from;

    /** @Async: chạy ở luồng khác, API trả lời ngay không chờ Gmail. */
    @Async
    public void sendOtp(String to, String otp) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(from);
            msg.setTo(to);
            msg.setSubject("Mã xác nhận đặt lại mật khẩu - Sport Shop");
            msg.setText("Mã OTP của bạn là: " + otp + "\n\n"
                    + "Mã có hiệu lực trong 5 phút. Tuyệt đối không chia sẻ mã này cho bất kỳ ai.\n"
                    + "Nếu bạn không yêu cầu đặt lại mật khẩu, hãy bỏ qua email này.");
            mailSender.send(msg);
        } catch (Exception e) {
            log.error("Gửi mail OTP thất bại tới {}", to, e);
        }
    }
}