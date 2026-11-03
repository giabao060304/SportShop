package com.sportshop.catalog.service;

import com.sportshop.catalog.dto.CatalogDtos.*;
import com.sportshop.catalog.entity.Brand;
import com.sportshop.catalog.repository.BrandRepository;
import com.sportshop.catalog.repository.ProductRepository;
import com.sportshop.common.exception.BusinessException;
import com.sportshop.common.exception.ConflictException;
import com.sportshop.common.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BrandService {

    private final BrandRepository brandRepository;
    private final ProductRepository productRepository;

    @Transactional(readOnly = true)
    public List<BrandResponse> list() {
        return brandRepository.findAll(Sort.by("name")).stream().map(BrandResponse::from).toList();
    }

    @Transactional
    public BrandResponse create(BrandRequest req) {
        if (brandRepository.existsByNameIgnoreCase(req.name().trim())) {
            throw new ConflictException("Thương hiệu đã tồn tại");
        }
        return BrandResponse.from(brandRepository.save(
                Brand.builder().name(req.name().trim()).logoUrl(req.logoUrl()).build()));
    }

    @Transactional
    public BrandResponse update(Long id, BrandRequest req) {
        Brand b = find(id);
        if (brandRepository.existsByNameIgnoreCaseAndIdNot(req.name().trim(), id)) {
            throw new ConflictException("Thương hiệu đã tồn tại");
        }
        b.setName(req.name().trim());
        b.setLogoUrl(req.logoUrl());
        return BrandResponse.from(b);
    }

    @Transactional
    public void delete(Long id) {
        Brand b = find(id);
        if (productRepository.existsByBrandId(id))
            throw new BusinessException("Thương hiệu còn sản phẩm");
        brandRepository.delete(b);
    }

    private Brand find(Long id) {
        return brandRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy thương hiệu id = " + id));
    }
}