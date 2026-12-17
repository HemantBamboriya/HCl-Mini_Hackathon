package com.lnct.pharmacy.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ExpiryStatusTest {
    private final LocalDate today = LocalDate.of(2026, 12, 17);

    @Test void pastDateIsExpired() { assertEquals(ExpiryStatus.EXPIRED, ExpiryStatus.of(today.minusDays(1), today)); }
    @Test void expiringTodayIsCritical() { assertEquals(ExpiryStatus.CRITICAL, ExpiryStatus.of(today, today)); }
    @Test void thirtyDaysIsCritical() { assertEquals(ExpiryStatus.CRITICAL, ExpiryStatus.of(today.plusDays(30), today)); }
    @Test void thirtyOneDaysIsWarning() { assertEquals(ExpiryStatus.WARNING, ExpiryStatus.of(today.plusDays(31), today)); }
    @Test void ninetyDaysIsWarning() { assertEquals(ExpiryStatus.WARNING, ExpiryStatus.of(today.plusDays(90), today)); }
    @Test void ninetyOneDaysIsSafe() { assertEquals(ExpiryStatus.SAFE, ExpiryStatus.of(today.plusDays(91), today)); }
}
