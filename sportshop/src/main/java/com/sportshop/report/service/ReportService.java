package com.sportshop.report.service;

import com.sportshop.common.exception.BusinessException;
import com.sportshop.report.dto.ReportDtos.*;
import com.sportshop.report.repository.ReportRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private final ReportRepository reportRepository;

    public RevenueReport revenue(LocalDate from, LocalDate to, String groupBy) {
        LocalDate[] r = range(from, to);
        boolean monthly = "month".equalsIgnoreCase(groupBy);
        LocalDateTime start = r[0].atStartOfDay();
        LocalDateTime end = r[1].plusDays(1).atStartOfDay(); // đến hết ngày "to"

        var rows = monthly ? reportRepository.revenueByMonth(start, end) : reportRepository.revenueByDay(start, end);
        List<RevenuePoint> points = rows.stream()
                .map(x -> new RevenuePoint(x.getPeriod(), x.getOrderCount(), x.getRevenue())).toList();

        long totalOrders = points.stream().mapToLong(RevenuePoint::orderCount).sum();
        BigDecimal totalRevenue = points.stream().map(RevenuePoint::revenue).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new RevenueReport(r[0], r[1], monthly ? "month" : "day", totalOrders, totalRevenue, points);
    }

    public List<StatusCount> orderStatusCounts() {
        return reportRepository.orderStatusCounts().stream()
                .map(x -> new StatusCount(x.getStatus(), x.getTotal())).toList();
    }

    public List<TopProduct> topProducts(LocalDate from, LocalDate to, int limit) {
        LocalDate[] r = range(from, to);
        return reportRepository.topProducts(r[0].atStartOfDay(), r[1].plusDays(1).atStartOfDay(), clamp(limit))
                .stream().map(x -> new TopProduct(x.getProductId(), x.getProductName(),
                        x.getQuantity(), x.getRevenue()))
                .toList();
    }

    public List<TopCustomer> topCustomers(LocalDate from, LocalDate to, int limit) {
        LocalDate[] r = range(from, to);
        return reportRepository.topCustomers(r[0].atStartOfDay(), r[1].plusDays(1).atStartOfDay(), clamp(limit))
                .stream().map(x -> new TopCustomer(x.getUserId(), x.getFullName(), x.getEmail(),
                        x.getOrderCount(), x.getSpent()))
                .toList();
    }

    /** Mặc định 30 ngày gần nhất, tối đa 366 ngày. */
    private LocalDate[] range(LocalDate from, LocalDate to) {
        LocalDate t = to != null ? to : LocalDate.now();
        LocalDate f = from != null ? from : t.minusDays(29);
        if (f.isAfter(t))
            throw new BusinessException("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc");
        if (ChronoUnit.DAYS.between(f, t) > 366)
            throw new BusinessException("Khoảng thời gian tối đa 366 ngày");
        return new LocalDate[] { f, t };
    }

    private int clamp(int limit) {
        return Math.min(Math.max(limit, 1), 100);
    }
}