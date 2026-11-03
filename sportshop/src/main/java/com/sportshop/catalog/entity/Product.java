package com.sportshop.catalog.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, unique = true, length = 220)
    private String slug;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "category_id", nullable = false)
    private Long categoryId;

    @Column(name = "brand_id")
    private Long brandId;

    @Column(nullable = false, length = 10)
    private String gender;

    @Column(name = "sport_type", length = 50)
    private String sportType;
    @Column(name = "ball_type", length = 30)
    private String ballType;
    @Column(nullable = false, precision = 12, scale = 0)
    private BigDecimal price; // mọi size cùng giá
    @Column(name = "original_price", precision = 12, scale = 0)
    private BigDecimal originalPrice; // giá gốc (niêm yết); null = không giảm giá
    @Column(nullable = false)
    private boolean active;
    @Builder.Default
    @Column(name = "is_new_arrival", nullable = false)
    private boolean newArrival = false;
    @Builder.Default
    @Column(name = "rating_avg", nullable = false, precision = 3, scale = 2)
    private BigDecimal ratingAvg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "review_count", nullable = false)
    private int reviewCount = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null)
            createdAt = LocalDateTime.now();
    }
}