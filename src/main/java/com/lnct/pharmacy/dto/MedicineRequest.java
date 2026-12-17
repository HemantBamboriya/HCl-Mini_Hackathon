package com.lnct.pharmacy.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Used for create and update. The batch fields are optional and only used on create (first stock). */
public record MedicineRequest(
        @NotBlank String name,
        String category,
        String manufacturer,
        String composition,
        String barcode,
        @NotNull @Positive BigDecimal price,
        @Min(0) Integer reorderLevel,
        String batchNumber,
        @Min(0) Integer quantity,
        LocalDate expiryDate) {}
