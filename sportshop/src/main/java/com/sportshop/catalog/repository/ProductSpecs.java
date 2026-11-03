
package com.sportshop.catalog.repository;

import com.sportshop.catalog.dto.CatalogDtos.ProductFilter;
import com.sportshop.catalog.entity.Product;
import com.sportshop.catalog.entity.ProductVariant;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ProductSpecs {

    private ProductSpecs() {
    }

    /**
     * Kết hợp tất cả điều kiện lọc sản phẩm.
     *
     * Chỉ thêm điều kiện khi người dùng cung cấp giá trị.
     */
    public static Specification<Product> filter(
            ProductFilter f,
            List<Long> categoryIds,
            boolean onlyActive) {

        return (root, query, cb) -> {

            List<Predicate> predicates = new ArrayList<>();

            // 1. Trạng thái sản phẩm
            if (onlyActive) {
                predicates.add(
                        cb.isTrue(root.get("active")));
            }
            if (f.newArrival() != null) {
                predicates.add(
                        cb.equal(root.get("newArrival"), f.newArrival()));
            }

            // 2. Từ khóa
            if (has(f.keyword())) {
                String keyword = "%"
                        + f.keyword().trim().toLowerCase(Locale.ROOT)
                        + "%";

                predicates.add(
                        cb.like(
                                cb.lower(root.get("name")),
                                keyword));
            }
            // Lọc sản phẩm được đánh dấu HÀNG MỚI VỀ
            if (f.newArrival() != null) {
                predicates.add(
                        cb.equal(root.get("newArrival"), f.newArrival()));
            }

            // 3. Danh mục (bao gồm danh mục con)
            if (categoryIds != null) {
                predicates.add(
                        root.get("categoryId").in(categoryIds));
            }

            // 4. Thương hiệu
            if (f.brandId() != null) {
                predicates.add(
                        cb.equal(
                                root.get("brandId"),
                                f.brandId()));
            }

            // 5. Giới tính
            if (has(f.gender())) {
                predicates.add(
                        cb.equal(
                                root.get("gender"),
                                f.gender().trim().toUpperCase(Locale.ROOT)));
            }

            // 6. Loại thể thao
            if (has(f.sportType())) {
                predicates.add(
                        cb.equal(
                                cb.lower(root.get("sportType")),
                                f.sportType().trim().toLowerCase(Locale.ROOT)));
            }

            // 7. Giá tối thiểu
            if (f.minPrice() != null) {
                predicates.add(
                        cb.greaterThanOrEqualTo(
                                root.<BigDecimal>get("price"),
                                f.minPrice()));
            }

            // 8. Giá tối đa
            if (f.maxPrice() != null) {
                predicates.add(
                        cb.lessThanOrEqualTo(
                                root.<BigDecimal>get("price"),
                                f.maxPrice()));
            }

            // 9. Loại bóng
            if (has(f.ballType())) {
                predicates.add(
                        cb.equal(
                                cb.upper(root.<String>get("ballType")),
                                f.ballType().trim().toUpperCase(Locale.ROOT)));
            }

            // 10. Size và màu của biến thể
            // Dùng EXISTS để tránh sản phẩm bị trùng.
            if (has(f.size()) || has(f.color())) {

                Subquery<Long> sq = query.subquery(Long.class);

                Root<ProductVariant> variant = sq.from(ProductVariant.class);

                List<Predicate> variantPredicates = new ArrayList<>();

                variantPredicates.add(
                        cb.equal(
                                variant.get("product"),
                                root));

                variantPredicates.add(
                        cb.isTrue(
                                variant.get("active")));

                if (has(f.size())) {
                    variantPredicates.add(
                            cb.equal(
                                    cb.upper(
                                            variant.<String>get("size")),
                                    f.size().trim().toUpperCase(Locale.ROOT)));
                }

                if (has(f.color())) {
                    variantPredicates.add(
                            cb.equal(
                                    cb.lower(
                                            variant.<String>get("color")),
                                    f.color().trim().toLowerCase(Locale.ROOT)));
                }

                sq.select(variant.<Long>get("id"))
                        .where(
                                variantPredicates.toArray(
                                        new Predicate[0]));

                predicates.add(cb.exists(sq));
            }

            return cb.and(
                    predicates.toArray(new Predicate[0]));
        };
    }

    private static boolean has(String value) {
        return value != null && !value.isBlank();
    }
}
