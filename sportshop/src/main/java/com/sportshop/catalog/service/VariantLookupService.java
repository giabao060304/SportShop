package com.sportshop.catalog.service;

import com.sportshop.catalog.entity.ProductVariant;
import com.sportshop.catalog.repository.ProductVariantRepository;
import com.sportshop.common.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class VariantLookupService {

    private final ProductVariantRepository variantRepository;

    @Transactional(readOnly = true)
    public Map<Long, ProductVariant> findAllWithProduct(Collection<Long> ids) {
        if (ids.isEmpty())
            return Map.of();
        return variantRepository.findAllWithProductByIdIn(ids).stream()
                .collect(Collectors.toMap(ProductVariant::getId, Function.identity()));
    }

    @Transactional(readOnly = true)
    public ProductVariant getWithProduct(Long id) {
        return variantRepository.findAllWithProductByIdIn(java.util.List.of(id)).stream().findFirst()
                .orElseThrow(() -> new NotFoundException("Không tìm thấy biến thể sản phẩm id = " + id));
    }
}