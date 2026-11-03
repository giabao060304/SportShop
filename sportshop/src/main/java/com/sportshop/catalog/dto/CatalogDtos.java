
package com.sportshop.catalog.dto;

import com.sportshop.catalog.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public final class CatalogDtos {

        private CatalogDtos() {
        }

        // ================= DANH MỤC =================

        public record CategoryRequest(
                        @NotBlank(message = "Tên danh mục không được trống") @Size(max = 100) String name,

                        Long parentId) {
        }

        public record CategoryResponse(
                        Long id,
                        String name,
                        String slug,
                        Long parentId) {
                public static CategoryResponse from(Category c) {
                        return new CategoryResponse(
                                        c.getId(),
                                        c.getName(),
                                        c.getSlug(),
                                        c.getParentId());
                }
        }

        public record CategoryNode(
                        Long id,
                        String name,
                        String slug,
                        List<CategoryNode> children) {
        }

        // ================= THƯƠNG HIỆU =================

        public record BrandRequest(
                        @NotBlank(message = "Tên thương hiệu không được trống") @Size(max = 100) String name,

                        @Size(max = 255) String logoUrl) {
        }

        public record BrandResponse(
                        Long id,
                        String name,
                        String logoUrl) {
                public static BrandResponse from(Brand b) {
                        return new BrandResponse(
                                        b.getId(),
                                        b.getName(),
                                        b.getLogoUrl());
                }
        }

        // ================= BIẾN THỂ =================

        public record VariantRequest(
                        @NotBlank(message = "SKU không được trống") @Size(max = 50) String sku,

                        @NotBlank(message = "Size không được trống") @Size(max = 10) String size,

                        @NotBlank(message = "Màu không được trống") @Size(max = 30) String color,

                        @PositiveOrZero(message = "Giá không được âm") @Digits(integer = 12, fraction = 0, message = "Giá phải là số nguyên (VNĐ)") BigDecimal price) {
        }

        public record VariantUpdateRequest(
                        @NotBlank @Size(max = 50) String sku,

                        @NotBlank @Size(max = 10) String size,

                        @NotBlank @Size(max = 30) String color,

                        boolean active,

                        @PositiveOrZero(message = "Giá không được âm") @Digits(integer = 12, fraction = 0) BigDecimal price) {
        }

        public record VariantResponse(
                        Long id,
                        String sku,
                        String size,
                        String color,
                        BigDecimal price,
                        int stockQuantity,
                        boolean active) {
                public static VariantResponse from(ProductVariant v) {
                        return new VariantResponse(
                                        v.getId(),
                                        v.getSku(),
                                        v.getSize(),
                                        v.getColor(),
                                        v.getEffectivePrice(),
                                        v.getStockQuantity(),
                                        v.isActive());
                }
        }

        // ================= HÌNH ẢNH =================

        public record ImageResponse(
                        Long id,
                        String url,
                        boolean main) {
                public static ImageResponse from(ProductImage i) {
                        return new ImageResponse(
                                        i.getId(),
                                        i.getUrl(),
                                        i.isMainImage());
                }
        }

        public record ImageOrderRequest(
                        @NotEmpty(message = "Thiếu danh sách ảnh") List<Long> imageIds) {
        }

        // ================= SẢN PHẨM =================

        /*
         * ballType:
         * MATCH = Bóng thi đấu
         * TRAINING = Bóng tập luyện
         * FUTSAL = Bóng futsal
         *
         * newArrival:
         * true = Hàng mới về
         * false = Sản phẩm thông thường
         * null = Chưa gửi giá trị
         */

        public record ProductRequest(
                        @NotBlank(message = "Tên sản phẩm không được trống") @Size(max = 200) String name,

                        String description,

                        @NotNull(message = "Chọn danh mục") Long categoryId,

                        Long brandId,

                        @NotBlank(message = "Chọn giới tính") @Pattern(regexp = "MEN|WOMEN|UNISEX|KIDS", message = "Giới tính không hợp lệ") String gender,

                        @Size(max = 50) String sportType,

                        @Pattern(regexp = "MATCH|TRAINING|FUTSAL", message = "Loại bóng không hợp lệ") String ballType,

                        @NotNull(message = "Nhập giá") @PositiveOrZero @Digits(integer = 12, fraction = 0) BigDecimal price,

                        @PositiveOrZero @Digits(integer = 12, fraction = 0) BigDecimal originalPrice,

                        @Valid List<VariantRequest> variants,

                        Boolean newArrival) {
        }

        public record ActiveRequest(
                        boolean active) {
        }

        // ================= DANH SÁCH SẢN PHẨM =================

        public record ProductSummary(
                        Long id,
                        String name,
                        String slug,
                        BigDecimal price,
                        BigDecimal originalPrice,
                        String gender,
                        String sportType,
                        String brandName,
                        String mainImageUrl,
                        BigDecimal ratingAvg,
                        int reviewCount,
                        boolean inStock,
                        boolean active,
                        boolean newArrival) {
        }

        // ================= CHI TIẾT SẢN PHẨM =================

        public record ProductDetail(
                        Long id,
                        String name,
                        String slug,
                        String description,
                        Long categoryId,
                        String categoryName,
                        Long brandId,
                        String brandName,
                        String gender,
                        String sportType,
                        BigDecimal price,
                        BigDecimal originalPrice,
                        boolean active,
                        BigDecimal ratingAvg,
                        int reviewCount,
                        List<ImageResponse> images,
                        List<VariantResponse> variants,
                        boolean newArrival) {
        }

        // ================= BỘ LỌC SẢN PHẨM =================

        public record ProductFilter(
                        String keyword,
                        Long categoryId,
                        Long brandId,
                        String gender,
                        String sportType,
                        BigDecimal minPrice,
                        BigDecimal maxPrice,
                        String size,
                        String color,
                        String ballType,
                        Boolean newArrival) {

                // Tương thích constructor cũ: 9 tham số
                public ProductFilter(
                                String keyword,
                                Long categoryId,
                                Long brandId,
                                String gender,
                                String sportType,
                                BigDecimal minPrice,
                                BigDecimal maxPrice,
                                String size,
                                String color) {
                        this(
                                        keyword,
                                        categoryId,
                                        brandId,
                                        gender,
                                        sportType,
                                        minPrice,
                                        maxPrice,
                                        size,
                                        color,
                                        null,
                                        null);
                }

                // Tương thích constructor cũ: 10 tham số
                public ProductFilter(
                                String keyword,
                                Long categoryId,
                                Long brandId,
                                String gender,
                                String sportType,
                                BigDecimal minPrice,
                                BigDecimal maxPrice,
                                String size,
                                String color,
                                String ballType) {
                        this(
                                        keyword,
                                        categoryId,
                                        brandId,
                                        gender,
                                        sportType,
                                        minPrice,
                                        maxPrice,
                                        size,
                                        color,
                                        ballType,
                                        null);
                }
        }
}
