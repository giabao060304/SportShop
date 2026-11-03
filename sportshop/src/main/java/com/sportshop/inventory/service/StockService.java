package com.sportshop.inventory.service;

import com.sportshop.catalog.repository.ProductVariantRepository;
import com.sportshop.common.exception.BusinessException;
import com.sportshop.common.exception.ConflictException;
import com.sportshop.common.exception.NotFoundException;
import com.sportshop.inventory.entity.StockMovement;
import com.sportshop.inventory.entity.StockReason;
import com.sportshop.inventory.repository.StockMovementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** CỔNG DUY NHẤT để đổi tồn kho: vừa cập nhật số lượng vừa ghi nhật ký. */
@Service
@RequiredArgsConstructor
public class StockService {

    private final ProductVariantRepository variantRepository;
    private final StockMovementRepository movementRepository;

    /**
     * Trừ kho khi đặt hàng. Không đủ hàng thì ném 409 và transaction của đơn bị
     * rollback.
     */
    @Transactional
    public void decrease(Long variantId, int qty, Long orderId, String label) {
        if (variantRepository.decreaseStock(variantId, qty) == 0) {
            throw new ConflictException("Sản phẩm \"" + label + "\" không đủ hàng hoặc đã ngừng bán");
        }
        writeLog(variantId, -qty, StockReason.ORDER, orderId, null, null);
    }

    /** Cộng lại kho (hủy đơn). */
    @Transactional
    public void increase(Long variantId, int qty, Long orderId, StockReason reason) {
        variantRepository.increaseStock(variantId, qty);
        writeLog(variantId, qty, reason, orderId, null, null);
    }

    /** Nhân viên nhập hàng. Trả về tồn kho sau khi nhập. */
    @Transactional
    public int importStock(Long variantId, int qty, Long staffId, String note) {
        if (qty <= 0)
            throw new BusinessException("Số lượng nhập phải lớn hơn 0");
        if (variantRepository.addStock(variantId, qty) == 0) {
            throw new NotFoundException("Không tìm thấy biến thể id = " + variantId);
        }
        return writeLog(variantId, qty, StockReason.IMPORT, null, note, staffId);
    }

    /**
     * Điều chỉnh sau kiểm kê: delta dương = tăng, âm = giảm. Không cho tồn kho âm.
     */
    @Transactional
    public int adjust(Long variantId, int delta, Long staffId, String note) {
        if (delta == 0)
            throw new BusinessException("Số lượng điều chỉnh phải khác 0");
        if (variantRepository.addStock(variantId, delta) == 0) {
            if (!variantRepository.existsById(variantId)) {
                throw new NotFoundException("Không tìm thấy biến thể id = " + variantId);
            }
            throw new ConflictException("Điều chỉnh này làm tồn kho bị âm");
        }
        return writeLog(variantId, delta, StockReason.ADJUST, null, note, staffId);
    }

    private int writeLog(Long variantId, int change, StockReason reason, Long orderId,
            String note, Long staffId) {
        int after = variantRepository.findStockById(variantId);
        movementRepository.save(StockMovement.builder()
                .variantId(variantId).changeQty(change).stockAfter(after)
                .reason(reason).refOrderId(orderId).note(note).createdBy(staffId).build());
        return after;
    }
}