package com.lnct.pharmacy.dto;

import java.util.List;

public record AlertSummaryResponse(long lowStockCount, long outOfStockCount, long expiringSoonCount,
                                   long expiredCount, List<AlertResponse> alerts) {}
