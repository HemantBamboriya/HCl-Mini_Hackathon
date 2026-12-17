package com.lnct.pharmacy.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Audit trail: who did what and when. */
@Entity
@Table(name = "stock_log")
public class StockLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String action;
    @Column(length = 500)
    private String details;
    @Column(name = "performed_by")
    private String performedBy;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "store_id")
    private Store store;

    public StockLog() {}
    public StockLog(String action, String details, String performedBy) {
        this.action = action; this.details = details; this.performedBy = performedBy;
        this.createdAt = LocalDateTime.now();
    }
    public Long getId() { return id; }
    public String getAction() { return action; }
    public String getDetails() { return details; }
    public String getPerformedBy() { return performedBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public Store getStore() { return store; }
    public void setStore(Store store) { this.store = store; }
}
