package com.sportshop.inventory.controller;

import com.sportshop.common.dto.PageResponse;
import com.sportshop.inventory.dto.InventoryDtos.*;
import com.sportshop.inventory.dto.LowStockItem;
import com.sportshop.inventory.repository.LowStockRepository;
import com.sportshop.inventory.repository.StockMovementRepository;
import com.sportshop.inventory.service.StockService;
import com.sportshop.user.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/staff/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final StockService stockService;
    private final StockMovementRepository movementRepository;
    private final LowStockRepository lowStockRepository;

    @PostMapping("/import")
    public StockResult importStock(@AuthenticationPrincipal CurrentUser staff,
            @Valid @RequestBody ImportRequest req) {
        int after = stockService.importStock(req.variantId(), req.quantity(), staff.id(), req.note());
        return new StockResult(req.variantId(), after);
    }

    @PostMapping("/adjust")
    public StockResult adjust(@AuthenticationPrincipal CurrentUser staff,
            @Valid @RequestBody AdjustRequest req) {
        int after = stockService.adjust(req.variantId(), req.delta(), staff.id(), req.note());
        return new StockResult(req.variantId(), after);
    }

    // Lịch sử xuất nhập của 1 biến thể, mới nhất trước
    @GetMapping("/variants/{variantId}/movements")
    public PageResponse<MovementResponse> movements(@PathVariable Long variantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by("createdAt").descending().and(Sort.by("id").descending()));
        return PageResponse.from(movementRepository.findByVariantId(variantId, pageable)
                .map(MovementResponse::from));
    }

    @GetMapping("/low-stock")
    public List<LowStockItem> lowStock(@RequestParam(defaultValue = "5") int threshold,
            @RequestParam(defaultValue = "50") int limit) {
        return lowStockRepository.findLowStock(threshold, PageRequest.of(0, Math.min(Math.max(limit, 1), 200)));
    }
}