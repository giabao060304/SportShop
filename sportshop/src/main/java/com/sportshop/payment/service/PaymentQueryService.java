package com.sportshop.payment.service;

import com.sportshop.common.dto.PageResponse;
import com.sportshop.common.exception.NotFoundException;
import com.sportshop.payment.dto.StaffPaymentDtos.*;
import com.sportshop.payment.entity.Payment;
import com.sportshop.payment.entity.TransactionStatus;
import com.sportshop.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaymentQueryService {

    private final PaymentRepository paymentRepository;

    @Transactional(readOnly = true)
    public PageResponse<PaymentItem> search(Long orderId, TransactionStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50),
                Sort.by("createdAt").descending().and(Sort.by("id").descending()));
        Page<Payment> result;
        if (orderId != null && status != null)
            result = paymentRepository.findByOrderIdAndStatus(orderId, status, pageable);
        else if (orderId != null)
            result = paymentRepository.findByOrderId(orderId, pageable);
        else if (status != null)
            result = paymentRepository.findByStatus(status, pageable);
        else
            result = paymentRepository.findAll(pageable);
        return PageResponse.from(result.map(PaymentItem::from));
    }

    @Transactional(readOnly = true)
    public PaymentDetail get(Long id) {
        return PaymentDetail.from(paymentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy giao dịch id = " + id)));
    }
}