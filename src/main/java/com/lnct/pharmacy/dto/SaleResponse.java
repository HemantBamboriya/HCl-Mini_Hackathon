package com.lnct.pharmacy.dto;

import com.lnct.pharmacy.entity.Sale;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SaleResponse(
        Long id, String billNumber, LocalDateTime saleTime, String customerName,
        BigDecimal totalAmount, String soldBy, List<SaleLine> items) {

    public record SaleLine(String medicineName, String batchNumber, int quantity,
                           BigDecimal unitPrice, BigDecimal lineTotal) {}

    public static SaleResponse from(Sale s) {
        List<SaleLine> lines = s.getDetails().stream()
                .map(d -> new SaleLine(d.getMedicine().getName(), d.getBatch().getBatchNumber(),
                        d.getQuantity(), d.getUnitPrice(), d.getLineTotal()))
                .toList();
        return new SaleResponse(s.getId(), s.getBillNumber(), s.getSaleTime(), s.getCustomerName(),
                s.getTotalAmount(), s.getSoldBy(), lines);
    }
}
