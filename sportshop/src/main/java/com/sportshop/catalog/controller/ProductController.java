
package com.sportshop.catalog.controller;

import com.sportshop.catalog.dto.CatalogDtos.*;
import com.sportshop.catalog.service.ProductService;
import com.sportshop.common.dto.PageResponse;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping
    public PageResponse<ProductSummary> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long brandId,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) String sportType,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(name = "size", required = false) String variantSize,
            @RequestParam(required = false) String color,
            @RequestParam(required = false) String ballType,

            // Chỉ lấy sản phẩm được đánh dấu NEW khi true
            @RequestParam(required = false) Boolean newArrival,

            @RequestParam(defaultValue = "newest") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(name = "limit", defaultValue = "12") int limit) {

        ProductFilter filter = new ProductFilter(
                keyword,
                categoryId,
                brandId,
                gender,
                sportType,
                minPrice,
                maxPrice,
                variantSize,
                color,
                ballType,
                newArrival);

        return productService.search(
                filter,
                true,
                sort,
                page,
                limit);
    }

    @GetMapping("/{slug}")
    public ProductDetail detail(@PathVariable String slug) {
        return productService.getBySlug(slug);
    }
}
