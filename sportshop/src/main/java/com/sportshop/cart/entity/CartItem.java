package com.sportshop.cart.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "cart_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CartItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cart_id", nullable = false)
    private Long cartId;

    @Column(name = "variant_id", nullable = false)
    private Long variantId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "printing_type", nullable = false, length = 16)
    private String printingType;

    @Column(name = "print_name", length = 30)
    private String printName;

    @Column(name = "print_number", length = 2)
    private String printNumber;

    @Column(name = "print_description", length = 255)
    private String printDescription;
}