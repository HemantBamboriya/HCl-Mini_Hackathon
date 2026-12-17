package com.lnct.pharmacy.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MedicineResponse(
        Long id, String name, String category, String manufacturer, String composition, String barcode,
        BigDecimal price, int reorderLevel,
        int stock,             // sellable units (non-expired)
        int expiredQuantity,   // units that can no longer be sold
        LocalDate nextExpiry, ExpiryStatus expiryStatus, boolean lowStock) {}
