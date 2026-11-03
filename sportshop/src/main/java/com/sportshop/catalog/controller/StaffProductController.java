package com.sportshop.catalog.controller;

import java.util.List;
import com.sportshop.catalog.dto.CatalogDtos.*;
import com.sportshop.catalog.service.ProductService;
import com.sportshop.common.dto.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/staff")
@RequiredArgsConstructor
public class StaffProductController {

    private final ProductService productService;

    // Nhân viên thấy cả sản phẩm đã ẩn
    @GetMapping("/products")
    public PageResponse<ProductSummary> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long brandId,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "newest") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(name = "limit", defaultValue = "20") int limit) {
        ProductFilter f = new ProductFilter(keyword, categoryId, brandId, null, null, minPrice, maxPrice, null, null);
        return productService.search(f, false, sort, page, limit);
    }

    @GetMapping("/products/{id}")
    public ProductDetail detail(@PathVariable Long id) {
        return productService.getDetailById(id);
    }

    @PostMapping("/products")
    public ResponseEntity<ProductDetail> create(@Valid @RequestBody ProductRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.create(req));
    }

    // PUT /api/staff/products/5/images/order { "imageIds": [3, 1, 2] }
    @PutMapping("/products/{id}/images/order")
    public List<ImageResponse> reorderImages(@PathVariable Long id, @Valid @RequestBody ImageOrderRequest req) {
        return productService.reorderImages(id, req.imageIds());
    }

    @PutMapping("/products/{id}")
    public ProductDetail update(@PathVariable Long id, @Valid @RequestBody ProductRequest req) {
        return productService.update(id, req);
    }

    @PutMapping("/products/{id}/active")
    public ProductDetail setActive(@PathVariable Long id, @RequestBody ActiveRequest req) {
        return productService.setActive(id, req.active());
    }

    // ----- biến thể -----
    @PostMapping("/products/{id}/variants")
    public ResponseEntity<VariantResponse> addVariant(@PathVariable Long id, @Valid @RequestBody VariantRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.addVariant(id, req));
    }

    @PutMapping("/variants/{variantId}")
    public VariantResponse updateVariant(@PathVariable Long variantId, @Valid @RequestBody VariantUpdateRequest req) {
        return productService.updateVariant(variantId, req);
    }

    // ----- ảnh -----
    @PostMapping(path = "/products/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImageResponse> addImage(@PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "false") boolean main) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.addImage(id, file, main));
    }

    @PutMapping("/products/{id}/images/{imageId}/main")
    public ResponseEntity<Void> setMain(@PathVariable Long id, @PathVariable Long imageId) {
        productService.setMainImage(id, imageId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/products/{id}/images/{imageId}")
    public ResponseEntity<Void> deleteImage(@PathVariable Long id, @PathVariable Long imageId) {
        productService.deleteImage(id, imageId);
        return ResponseEntity.noContent().build();
    }
}