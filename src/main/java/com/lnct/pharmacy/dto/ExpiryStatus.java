package com.lnct.pharmacy.dto;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Colour-coded expiry bucket: EXPIRED(red) / CRITICAL <=30d(orange) / WARNING <=90d(yellow) / SAFE(green). */
public enum ExpiryStatus {
    EXPIRED, CRITICAL, WARNING, SAFE, NO_STOCK;

    public static ExpiryStatus of(LocalDate expiry, LocalDate today) {
        long days = ChronoUnit.DAYS.between(today, expiry);
        if (days < 0) return EXPIRED;
        if (days <= 30) return CRITICAL;
        if (days <= 90) return WARNING;
        return SAFE;
    }
}
