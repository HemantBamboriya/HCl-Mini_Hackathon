package com.lnct.pharmacy.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.lnct.pharmacy.entity.Store;
import com.lnct.pharmacy.repository.BatchRepository;
import com.lnct.pharmacy.repository.StoreRepository;
import java.time.LocalDate;

/** Runs every morning at 08:00 (and once at start-up) and writes expiry alerts to the audit log. */
@Component
public class ExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(ExpiryScheduler.class);
    private final AuditService audit;
    private final StoreRepository stores;
    private final BatchRepository batches;

    @Autowired
    public ExpiryScheduler(AuditService audit, StoreRepository stores, BatchRepository batches) {
        this.audit = audit;
        this.stores = stores;
        this.batches = batches;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() { check(); }

    @Scheduled(cron = "0 0 8 * * *")
    public void check() {
        LocalDate today = LocalDate.now();
        for (Store store : stores.findAll()) {
            int soon = batches.findExpiringBetweenInStore(store.getId(), today, today.plusDays(30)).size();
            int expired = batches.findExpiredInStore(store.getId(), today).size();
            String message = soon + " batch(es) expiring within 30 days, " + expired + " batch(es) already expired";
            log.warn("EXPIRY ALERT for store {}: {}", store.getId(), message);
            audit.logForStore(store, "EXPIRY_ALERT", message);
        }
    }
}
