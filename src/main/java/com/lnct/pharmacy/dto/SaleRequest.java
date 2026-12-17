package com.lnct.pharmacy.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public record SaleRequest(
        String customerName,
        @NotEmpty @Valid List<Item> items) {

    /** batchNumber is optional: when blank the system picks batches automatically (FEFO). */
    public record Item(@NotNull Long medicineId, @Min(1) int quantity, String batchNumber) {}
}
