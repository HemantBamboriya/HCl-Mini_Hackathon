package com.lnct.pharmacy.controller;

import static com.lnct.pharmacy.dto.ReportDtos.*;

import com.lnct.pharmacy.dto.StockLogResponse;
import com.lnct.pharmacy.service.AuditService;
import com.lnct.pharmacy.service.ReportService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ReportController {

    private final ReportService reportService;
    private final AuditService auditService;

    @Autowired
    public ReportController(ReportService reportService, AuditService auditService) {
        this.reportService = reportService;
        this.auditService = auditService;
    }

    @GetMapping("/reports/daily-sales")
    public DailySalesReport daily(@RequestParam(required = false)
                                  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return reportService.dailySales(date == null ? LocalDate.now() : date);
    }

    @GetMapping("/reports/dashboard")
    public DashboardSummary dashboard() { return reportService.dashboard(); }

    @GetMapping("/reports/top-selling")
    public List<TopMedicine> topSelling(@RequestParam(defaultValue = "30") int days) { return reportService.topSelling(days); }

    @GetMapping("/reports/reorder-list")
    public List<ReorderSuggestion> reorder() { return reportService.reorderList(); }

    @GetMapping("/audit-log")
    public List<StockLogResponse> audit() { return auditService.recent(); }
}
