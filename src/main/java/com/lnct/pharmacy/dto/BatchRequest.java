package com.lnct.pharmacy.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record BatchRequest(
        @NotBlank String batchNumber,
        @Min(1) int quantity,
        @NotNull LocalDate expiryDate) {}
