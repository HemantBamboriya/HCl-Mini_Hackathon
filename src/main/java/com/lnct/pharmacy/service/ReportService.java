package com.lnct.pharmacy.service;

import static com.lnct.pharmacy.dto.ReportDtos.*;

import com.lnct.pharmacy.dto.MedicineResponse;
import com.lnct.pharmacy.dto.SaleResponse;
import com.lnct.pharmacy.entity.Batch;
import com.lnct.pharmacy.entity.Sale;
import com.lnct.pharmacy.repository.*;
import com.lnct.pharmacy.security.StoreContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {

    private final SaleRepository saleRepo;
    private final SaleDetailRepository detailRepo;
    private final MedicineRepository medicineRepo;
    private final BatchRepository batchRepo;
    private final StockService stockService;
    private final StoreContext storeContext;

    @Autowired
    public ReportService(SaleRepository saleRepo, SaleDetailRepository detailRepo, MedicineRepository medicineRepo,
                         BatchRepository batchRepo, StockService stockService, StoreContext storeContext) {
        this.saleRepo = saleRepo;
        this.detailRepo = detailRepo;
        this.medicineRepo = medicineRepo;
        this.batchRepo = batchRepo;
        this.stockService = stockService;
        this.storeContext = storeContext;
    }

    @Transactional(readOnly = true)
    public DailySalesReport dailySales(LocalDate date) {
        List<SaleResponse> sales = salesBetween(date.atStartOfDay(),date.plusDays(1).atStartOfDay())
                .stream().map(SaleResponse::from).toList();
        BigDecimal revenue = sales.stream().map(SaleResponse::totalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        int items = 0;
        Map<String, TopMedicine> top = new HashMap<>();
        for (SaleResponse s : sales) {
            for (SaleResponse.SaleLine l : s.items()) {
                items += l.quantity();
                top.merge(l.medicineName(), new TopMedicine(l.medicineName(), l.quantity(), l.lineTotal()),
                        (a, b) -> new TopMedicine(a.name(), a.quantity() + b.quantity(), a.revenue().add(b.revenue())));
            }
        }
        List<TopMedicine> topList = top.values().stream()
                .sorted(Comparator.comparingLong(TopMedicine::quantity).reversed()).toList();
        return new DailySalesReport(date, sales.size(), items, revenue, topList, sales);
    }

    @Transactional(readOnly = true)
    public List<TopMedicine> topSelling(int days) {
        LocalDateTime from = LocalDate.now().minusDays(days - 1L).atStartOfDay();
        Long storeId=storeContext.currentStoreIdOrNull();
        return (storeId==null?detailRepo.topSelling(from):detailRepo.topSellingInStore(storeId,from)).stream()
                .map(o -> new TopMedicine((String) o[0], ((Number) o[1]).longValue(), (BigDecimal) o[2]))
                .limit(10).toList();
    }

    @Transactional(readOnly = true)
    public DashboardSummary dashboard() {
        LocalDate today = LocalDate.now();
        List<SaleResponse> todays = salesBetween(today.atStartOfDay(),today.plusDays(1).atStartOfDay())
                .stream().map(SaleResponse::from).toList();
        BigDecimal todayRevenue = todays.stream().map(SaleResponse::totalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        Long storeId=storeContext.currentStoreIdOrNull();
        List<Batch> expired = storeId==null?batchRepo.findExpired(today):batchRepo.findExpiredInStore(storeId,today);
        BigDecimal loss = expired.stream()
                .map(b -> b.getMedicine().getPrice().multiply(BigDecimal.valueOf(b.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 7-day revenue trend
        Map<LocalDate, BigDecimal> perDay = new TreeMap<>();
        for (int i = 6; i >= 0; i--) perDay.put(today.minusDays(i), BigDecimal.ZERO);
        List<Sale> week = salesBetween(today.minusDays(6).atStartOfDay(),today.plusDays(1).atStartOfDay());
        for (Sale s : week) perDay.merge(s.getSaleTime().toLocalDate(), s.getTotalAmount(), BigDecimal::add);
        List<TrendPoint> trend = perDay.entrySet().stream().map(e -> new TrendPoint(e.getKey(), e.getValue())).toList();

        return new DashboardSummary(todayRevenue, todays.size(), storeId==null?medicineRepo.count():medicineRepo.countByStoreId(storeId),
                stockService.lowStock().size(), stockService.expiring(30).size(), expired.size(), loss, trend);
    }

    /** Low-stock items with a suggested order quantity based on the last 30 days of sales. */
    @Transactional(readOnly = true)
    public List<ReorderSuggestion> reorderList() {
        Map<Long, Long> sold = new HashMap<>();
        Long storeId=storeContext.currentStoreIdOrNull();
        List<Object[]> soldRows=storeId==null?detailRepo.soldSince(LocalDate.now().minusDays(30).atStartOfDay()):detailRepo.soldSinceInStore(storeId,LocalDate.now().minusDays(30).atStartOfDay());
        for (Object[] o : soldRows)
            sold.put((Long) o[0], ((Number) o[1]).longValue());
        List<ReorderSuggestion> out = new ArrayList<>();
        for (MedicineResponse m : stockService.lowStock()) {
            long s30 = sold.getOrDefault(m.id(), 0L);
            long target = Math.max(s30, m.reorderLevel() * 2L);
            out.add(new ReorderSuggestion(m.id(), m.name(), m.stock(), m.reorderLevel(), s30,
                    (int) Math.max(target - m.stock(), 0)));
        }
        return out;
    }

    private List<Sale> salesBetween(LocalDateTime from,LocalDateTime to){Long storeId=storeContext.currentStoreIdOrNull();return storeId==null?
            saleRepo.findBySaleTimeBetweenOrderBySaleTimeDesc(from,to):saleRepo.findByStoreIdAndSaleTimeBetweenOrderBySaleTimeDesc(storeId,from,to);}
}
