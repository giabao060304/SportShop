package com.sportshop.review.service;

import com.sportshop.catalog.dto.CatalogDtos.ProductSummary;
import com.sportshop.catalog.service.ProductService;
import com.sportshop.common.dto.PageResponse;
import com.sportshop.review.entity.Wishlist;
import com.sportshop.review.entity.WishlistId;
import com.sportshop.review.repository.WishlistRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class WishlistService {

    private final WishlistRepository wishlistRepository;
    private final ProductService productService;

    /** Thêm lần 2 vẫn thành công, không tạo trùng. */
    @Transactional
    public void add(Long userId, Long productId) {
        productService.requireActive(productId);
        WishlistId id = new WishlistId(userId, productId);
        if (!wishlistRepository.existsById(id)) {
            wishlistRepository.save(new Wishlist(id));
        }
    }

    @Transactional
    public void remove(Long userId, Long productId) {
        wishlistRepository.deleteById(new WishlistId(userId, productId));
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductSummary> list(Long userId, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50),
                Sort.by("createdAt").descending());
        Page<Wishlist> result = wishlistRepository.findByIdUserId(userId, pageable);

        List<Long> ids = result.getContent().stream().map(w -> w.getId().getProductId()).toList();
        List<ProductSummary> products = productService.getSummariesByIds(ids);
        return new PageResponse<>(products, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isLast());
    }
}