package com.lnct.pharmacy.dto;

import com.lnct.pharmacy.entity.StockLog;
import java.time.LocalDateTime;

/** JSON-safe audit entry; intentionally excludes the lazy Store association. */
public record StockLogResponse(LocalDateTime createdAt, String action, String details, String performedBy) {
    public static StockLogResponse from(StockLog log) {
        return new StockLogResponse(log.getCreatedAt(), log.getAction(), log.getDetails(), log.getPerformedBy());
    }
}
