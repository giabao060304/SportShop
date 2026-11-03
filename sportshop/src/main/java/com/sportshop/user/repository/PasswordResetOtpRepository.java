package com.sportshop.user.repository;

import com.sportshop.user.entity.PasswordResetOtp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PasswordResetOtpRepository extends JpaRepository<PasswordResetOtp, Long> {

    // Mã mới nhất của email, bất kể đã dùng hay chưa (để chặn gửi dồn dập)
    Optional<PasswordResetOtp> findFirstByEmailOrderByCreatedAtDesc(String email);

    // Mã mới nhất còn hiệu lực chưa dùng (để kiểm tra khi đặt lại mật khẩu)
    Optional<PasswordResetOtp> findFirstByEmailAndUsedFalseOrderByCreatedAtDesc(String email);

    // Vô hiệu hóa mọi mã cũ khi cấp mã mới
    @Modifying(clearAutomatically = true)
    @Query("UPDATE PasswordResetOtp o SET o.used = true WHERE o.email = :email AND o.used = false")
    void invalidateAll(@Param("email") String email);
}