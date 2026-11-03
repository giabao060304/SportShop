package com.sportshop.order.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "order_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;

    @Column(name = "variant_id", nullable = false)
    private Long variantId;

    // Chụp lại tại thời điểm mua: đổi tên/giá sản phẩm sau này không ảnh hưởng đơn
    // cũ
    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;

    @Column(nullable = false, length = 10)
    private String size;

    @Column(nullable = false, length = 30)
    private String color;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 0)
    private BigDecimal unitPrice;

    @Column(nullable = false)
    private int quantity;

    @Builder.Default
    @Column(name = "printing_type", nullable = false, length = 30)
    private String printingType = "NONE";

    @PrePersist
    @PreUpdate
    public void ensurePrintingType() {
        if (printingType == null || printingType.isBlank()) {
            printingType = "NONE";
        }
    }

    @Column(name = "print_name", length = 30)
    private String printName;

    @Column(name = "print_number", length = 2)
    private String printNumber;

    @Column(name = "print_description", length = 255)
    private String printDescription;
}