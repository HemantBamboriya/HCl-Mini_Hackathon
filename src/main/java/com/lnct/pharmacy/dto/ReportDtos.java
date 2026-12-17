package com.lnct.pharmacy.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class ReportDtos {
    private ReportDtos() {}

    public record TopMedicine(String name, long quantity, BigDecimal revenue) {}

    public record TrendPoint(LocalDate date, BigDecimal revenue) {}

    public record DailySalesReport(LocalDate date, int totalBills, int totalItemsSold, BigDecimal totalRevenue,
                                   List<TopMedicine> topMedicines, List<SaleResponse> sales) {}

    public record DashboardSummary(BigDecimal todayRevenue, int todayBills, long totalMedicines,
                                   int lowStockCount, int expiringSoonCount, int expiredBatchCount,
                                   BigDecimal expiredStockLoss, List<TrendPoint> trend) {}

    public record ReorderSuggestion(Long medicineId, String name, int stock, int reorderLevel,
                                    long soldLast30Days, int suggestedQuantity) {}
}
