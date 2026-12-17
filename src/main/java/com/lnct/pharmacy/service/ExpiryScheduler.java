package com.lnct.pharmacy.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Runs every morning at 08:00 (and once at start-up) and writes expiry alerts to the audit log. */
@Component
public class ExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(ExpiryScheduler.class);
    private final StockService stockService;
    private final AuditService audit;

    @Autowired
    public ExpiryScheduler(StockService stockService, AuditService audit) {
        this.stockService = stockService;
        this.audit = audit;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() { check(); }

    @Scheduled(cron = "0 0 8 * * *")
    public void check() {
        int soon = stockService.expiring(30).size();
        int expired = stockService.expired().size();
        String msg = soon + " batch(es) expiring within 30 days, " + expired + " batch(es) already expired";
        log.warn("EXPIRY ALERT: {}", msg);
        audit.log("EXPIRY_ALERT", msg);
    }
}
