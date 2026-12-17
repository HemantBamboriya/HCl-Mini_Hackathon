package com.lnct.pharmacy.dto;

import java.time.LocalDate;

public record AlertResponse(Long medicineId, String medicineName, Long batchId, String batchNumber,
                            int availableQuantity, LocalDate expiryDate, String alertType, String priority) {}
