package com.sportshop.report.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class ReportDtos {

    private ReportDtos() {
    }

    public record RevenuePoint(String period, long orderCount, BigDecimal revenue) {
    }

    public record RevenueReport(LocalDate from, LocalDate to, String groupBy,
            long totalOrders, BigDecimal totalRevenue, List<RevenuePoint> points) {
    }

    public record StatusCount(String status, long total) {
    }

    public record TopProduct(Long productId, String productName, long quantity, BigDecimal revenue) {
    }

    public record TopCustomer(Long userId, String fullName, String email, long orderCount, BigDecimal spent) {
    }
}