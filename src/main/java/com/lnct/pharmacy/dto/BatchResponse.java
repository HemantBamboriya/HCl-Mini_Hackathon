package com.lnct.pharmacy.dto;

import com.lnct.pharmacy.entity.Batch;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public record BatchResponse(
        Long id, Long medicineId, String medicineName, String batchNumber,
        int quantity, LocalDate expiryDate, long daysToExpiry, ExpiryStatus status) {

    public static BatchResponse from(Batch b) {
        LocalDate today = LocalDate.now();
        return new BatchResponse(b.getId(), b.getMedicine().getId(), b.getMedicine().getName(),
                b.getBatchNumber(), b.getQuantity(), b.getExpiryDate(),
                ChronoUnit.DAYS.between(today, b.getExpiryDate()), ExpiryStatus.of(b.getExpiryDate(), today));
    }
}
