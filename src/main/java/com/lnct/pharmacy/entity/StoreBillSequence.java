package com.lnct.pharmacy.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Persistent per-store bill sequence; updated under the store row lock in the sale transaction. */
@Entity
@Table(name = "store_bill_sequence")
public class StoreBillSequence {
    @Id
    @Column(name = "store_id", nullable = false)
    private Long storeId;

    @Column(name = "last_sequence", nullable = false)
    private long lastSequence;

    protected StoreBillSequence() {}

    public StoreBillSequence(Long storeId, long lastSequence) {
        this.storeId = storeId;
        this.lastSequence = lastSequence;
    }

    public Long getStoreId() { return storeId; }
    public long getLastSequence() { return lastSequence; }
    public void setLastSequence(long lastSequence) { this.lastSequence = lastSequence; }
}
