package com.sportshop.report.repository;

import com.sportshop.order.entity.Order;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Chỉ đọc. Dùng SQL thuần vì có GROUP BY và nhiều bảng. Alias đặt trong ngoặc
 * kép để giữ chữ hoa.
 */
public interface ReportRepository extends Repository<Order, Long> {

    interface RevenueRow {
        String getPeriod();

        Long getOrderCount();

        BigDecimal getRevenue();
    }

    interface StatusRow {
        String getStatus();

        Long getTotal();
    }

    interface TopProductRow {
        Long getProductId();

        String getProductName();

        Long getQuantity();

        BigDecimal getRevenue();
    }

    interface TopCustomerRow {
        Long getUserId();

        String getFullName();

        String getEmail();

        Long getOrderCount();

        BigDecimal getSpent();
    }

    @Query(nativeQuery = true, value = """
                SELECT to_char(h.changed_at, 'YYYY-MM-DD') AS "period",
                       COUNT(*) AS "orderCount",
                       COALESCE(SUM(o.total_amount), 0) AS "revenue"
                FROM order_status_history h JOIN orders o ON o.id = h.order_id
                WHERE h.to_status = 'COMPLETED' AND h.changed_at >= :from AND h.changed_at < :to
                GROUP BY 1 ORDER BY 1
            """)
    List<RevenueRow> revenueByDay(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query(nativeQuery = true, value = """
                                SELECT to_char(h.changed_at, 'YYYY-MM') AS "period",
                                       COUNT(*) AS "orderCount",
                                       COALESCE(SUM(o.total_amount), 0) AS "revenue"
                                FROM order_status_history h JOIN orders o ON o.id = h.order_id
                                       WHERE h.to_status = 'COMPLETED' AND o.status = 'COMPLETED' AND o.payment_status = 'PAID'
            AND h.changed_at >= :from AND h.changed_at < :to
                                GROUP BY 1 ORDER BY 1
                            """)
    List<RevenueRow> revenueByMonth(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query(nativeQuery = true, value = """
                SELECT status AS "status", COUNT(*) AS "total" FROM orders GROUP BY status ORDER BY status
            """)

    List<StatusRow> orderStatusCounts();

    @Query(nativeQuery = true, value = """
                        SELECT p.id AS "productId", p.name AS "productName",
                               SUM(oi.quantity) AS "quantity", SUM(oi.unit_price * oi.quantity) AS "revenue"
                        FROM order_items oi
                        JOIN orders o ON o.id = oi.order_id
                        JOIN order_status_history h ON h.order_id = o.id AND h.to_status = 'COMPLETED'
                        JOIN product_variants v ON v.id = oi.variant_id
                        JOIN products p ON p.id = v.product_id
                         WHERE h.to_status = 'COMPLETED' AND o.status = 'COMPLETED' AND o.payment_status = 'PAID'
            AND h.changed_at >= :from AND h.changed_at < :to
                        GROUP BY p.id, p.name
                        ORDER BY SUM(oi.quantity) DESC, p.id
                        LIMIT :limit
                    """)
    List<TopProductRow> topProducts(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
            @Param("limit") int limit);

    @Query(nativeQuery = true, value = """
                        SELECT u.id AS "userId", u.full_name AS "fullName", u.email AS "email",
                               COUNT(o.id) AS "orderCount", SUM(o.total_amount) AS "spent"
                        FROM orders o
                        JOIN order_status_history h ON h.order_id = o.id AND h.to_status = 'COMPLETED'
                        JOIN users u ON u.id = o.user_id
                         WHERE o.status = 'COMPLETED' AND o.payment_status = 'PAID'
            AND h.changed_at >= :from AND h.changed_at < :to
                        GROUP BY u.id, u.full_name, u.email
                        ORDER BY SUM(o.total_amount) DESC, u.id
                        LIMIT :limit
                    """)

    List<TopCustomerRow> topCustomers(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
            @Param("limit") int limit);
}