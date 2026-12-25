package com.sportshop.order.service;

import com.sportshop.common.dto.PageResponse;
import com.sportshop.common.exception.BusinessException;
import com.sportshop.common.exception.ConflictException;
import com.sportshop.common.exception.NotFoundException;
import com.sportshop.common.setting.SettingService;
import com.sportshop.inventory.entity.StockReason;
import com.sportshop.inventory.service.StockService;
import com.sportshop.order.dto.ReturnDtos.ReturnRequestResponse;
import com.sportshop.order.entity.*;
import com.sportshop.order.repository.OrderRepository;
import com.sportshop.order.repository.OrderStatusHistoryRepository;
import com.sportshop.order.repository.ReturnRequestRepository;
import com.sportshop.storage.service.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReturnService {

    private static final int MAX_IMAGES = 5;

    private final ReturnRequestRepository returnRepository;
    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final StockService stockService;
    private final StorageService storage;
    private final SettingService settings;

    // ================= Khách =================

    @Transactional
    public ReturnRequestResponse create(Long userId, Long orderId, String reason, List<MultipartFile> images) {
        if (reason == null || reason.isBlank())
            throw new BusinessException("Vui lòng nhập nhận xét / lý do trả hàng");
        if (reason.trim().length() > 500)
            throw new BusinessException("Nhận xét tối đa 500 ký tự");
        List<MultipartFile> files = images == null ? List.of()
                : images.stream().filter(f -> !f.isEmpty()).toList();
        if (files.isEmpty())
            throw new BusinessException("Vui lòng chụp ảnh minh chứng");
        if (files.size() > MAX_IMAGES)
            throw new BusinessException("Tối đa " + MAX_IMAGES + " ảnh minh chứng");

        // Khóa đơn: chặn 2 yêu cầu gửi cùng lúc
        Order o = orderRepository.findByIdForUpdate(orderId)
                .filter(x -> x.getUserId().equals(userId))
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng id = " + orderId));
        if (o.getStatus() != OrderStatus.COMPLETED)
            throw new BusinessException("Chỉ gửi yêu cầu trả hàng cho đơn đã nhận hàng (hoàn tất)");

        int days = settings.getInt("RETURN_WINDOW_DAYS", 7);
        LocalDateTime receivedAt = historyRepository.findLastChangedAt(orderId, OrderStatus.COMPLETED)
                .orElse(o.getCreatedAt());
        if (receivedAt.plusDays(days).isBefore(LocalDateTime.now()))
            throw new BusinessException("Đã quá " + days + " ngày kể từ khi nhận hàng, không thể trả hàng");
        if (returnRepository.existsByOrderId(orderId))
            throw new ConflictException("Đơn này đã có yêu cầu trả hàng");

        List<String> urls = new ArrayList<>();
        for (MultipartFile f : files)
            urls.add(storage.save(f));

        ReturnRequest r = returnRepository.save(ReturnRequest.builder()
                .orderId(orderId).userId(userId).reason(reason.trim())
                .status(ReturnStatus.PENDING).imageUrls(urls).build());
        return ReturnRequestResponse.from(r);
    }

    @Transactional(readOnly = true)
    public ReturnRequestResponse getMine(Long userId, Long orderId) {
        orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng id = " + orderId));
        return returnRepository.findByOrderId(orderId).map(ReturnRequestResponse::from)
                .orElseThrow(() -> new NotFoundException("Đơn này chưa có yêu cầu trả hàng"));
    }

    // ================= Nhân viên =================

    @Transactional(readOnly = true)
    public PageResponse<ReturnRequestResponse> list(ReturnStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50),
                Sort.by("createdAt").descending());
        Page<ReturnRequest> result = status == null
                ? returnRepository.findAll(pageable)
                : returnRepository.findByStatus(status, pageable);
        return PageResponse.from(result.map(ReturnRequestResponse::from));
    }

    @Transactional(readOnly = true)
    public ReturnRequestResponse get(Long id) {
        return ReturnRequestResponse.from(returnRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy yêu cầu trả hàng id = " + id)));
    }

    /** Chủ shop thấy ổn: chấp nhận trả hàng, hàng về kho thì cộng lại tồn. */
    @Transactional
    public ReturnRequestResponse approve(Long id, Long staffId, String note) {
        ReturnRequest r = lockPending(id);
        Order o = orderRepository.findByIdForUpdate(r.getOrderId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng id = " + r.getOrderId()));
        if (o.getStatus() != OrderStatus.COMPLETED)
            throw new BusinessException("Đơn không còn ở trạng thái hoàn tất");

        for (OrderItem it : o.getItems()) {
            stockService.increase(it.getVariantId(), it.getQuantity(), o.getId(), StockReason.RETURN);
        }
        OrderStatus from = o.getStatus();
        o.transitionTo(OrderStatus.RETURNED);
        String n = "Chấp nhận trả hàng"
                + (o.getPaymentStatus() == PaymentStatus.PAID ? " (cần hoàn tiền cho khách)" : "");
        historyRepository.save(OrderStatusHistory.builder()
                .orderId(o.getId()).fromStatus(from).toStatus(OrderStatus.RETURNED)
                .changedBy(staffId).note(n).build());

        decide(r, ReturnStatus.APPROVED, staffId, note);
        return ReturnRequestResponse.from(r);
    }

    @Transactional
    public ReturnRequestResponse reject(Long id, Long staffId, String note) {
        if (note == null || note.isBlank())
            throw new BusinessException("Vui lòng ghi lý do từ chối");
        ReturnRequest r = lockPending(id);
        decide(r, ReturnStatus.REJECTED, staffId, note);
        return ReturnRequestResponse.from(r);
    }

    private ReturnRequest lockPending(Long id) {
        ReturnRequest r = returnRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy yêu cầu trả hàng id = " + id));
        if (r.getStatus() != ReturnStatus.PENDING)
            throw new BusinessException("Yêu cầu này đã được xử lý");
        return r;
    }

    private void decide(ReturnRequest r, ReturnStatus status, Long staffId, String note) {
        r.setStatus(status);
        r.setDecidedBy(staffId);
        r.setDecidedAt(LocalDateTime.now());
        r.setStaffNote(note == null || note.isBlank() ? null : note.trim());
    }
}
