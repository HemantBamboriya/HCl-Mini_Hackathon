package com.lnct.pharmacy.service;

import com.lnct.pharmacy.dto.AlertResponse;
import com.lnct.pharmacy.dto.AlertSummaryResponse;
import com.lnct.pharmacy.dto.BatchResponse;
import com.lnct.pharmacy.dto.MedicineResponse;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds a live alert view from the current store's existing medicine and batch records. */
@Service
public class AlertService {
    private final StockService stockService;

    public AlertService(StockService stockService) { this.stockService = stockService; }

    @Transactional(readOnly = true)
    public AlertSummaryResponse currentStoreAlerts() {
        List<MedicineResponse> medicines = stockService.list(null, null);
        List<BatchResponse> expiring = stockService.expiring(30);
        List<BatchResponse> expired = stockService.expired();
        List<AlertResponse> alerts = new ArrayList<>();
        long lowStockCount = 0;
        long outOfStockCount = 0;

        for (MedicineResponse medicine : medicines) {
            if (medicine.stock() == 0) {
                outOfStockCount++;
                alerts.add(new AlertResponse(medicine.id(), medicine.name(), null, "—", 0,
                        null, "OUT_OF_STOCK", "CRITICAL"));
            } else if (medicine.stock() <= medicine.reorderLevel()) {
                lowStockCount++;
                alerts.add(new AlertResponse(medicine.id(), medicine.name(), null, "—", medicine.stock(),
                        medicine.nextExpiry(), "LOW_STOCK", "WARNING"));
            }
        }

        for (BatchResponse batch : expiring) {
            String priority = batch.daysToExpiry() <= 7 ? "CRITICAL" : "WARNING";
            alerts.add(new AlertResponse(batch.medicineId(), batch.medicineName(), batch.id(), batch.batchNumber(),
                    batch.quantity(), batch.expiryDate(), "EXPIRING_SOON", priority));
        }
        for (BatchResponse batch : expired) {
            alerts.add(new AlertResponse(batch.medicineId(), batch.medicineName(), batch.id(), batch.batchNumber(),
                    batch.quantity(), batch.expiryDate(), "EXPIRED", "CRITICAL"));
        }

        alerts.sort(Comparator.comparingInt((AlertResponse alert) -> alert.priority().equals("CRITICAL") ? 0 : 1)
                .thenComparing(AlertResponse::expiryDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(AlertResponse::medicineName, String.CASE_INSENSITIVE_ORDER));

        return new AlertSummaryResponse(lowStockCount, outOfStockCount, expiring.size(), expired.size(),
                List.copyOf(alerts));
    }
}
