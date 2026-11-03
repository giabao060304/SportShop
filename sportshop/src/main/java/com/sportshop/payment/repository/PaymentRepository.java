package com.sportshop.payment.repository;

import com.sportshop.payment.entity.Payment;
import com.sportshop.payment.entity.TransactionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    // Khóa dòng: VNPay gọi IPN và trình duyệt khách quay về gần như cùng lúc, chỉ 1
    // bên được xử lý
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payment p WHERE p.id = :id")
    Optional<Payment> findByIdForUpdate(@Param("id") Long id);

    // ----- Nhân viên xem giao dịch (có phân trang) -----

    Page<Payment> findByOrderId(Long orderId, Pageable pageable);

    Page<Payment> findByStatus(TransactionStatus status, Pageable pageable);

    Page<Payment> findByOrderIdAndStatus(Long orderId, TransactionStatus status, Pageable pageable);
}