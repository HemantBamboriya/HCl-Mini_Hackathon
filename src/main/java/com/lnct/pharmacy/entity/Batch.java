package com.lnct.pharmacy.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "batch", uniqueConstraints = @UniqueConstraint(columnNames = {"medicine_id", "batch_number"}))
public class Batch {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "medicine_id")
    private Medicine medicine;
    @Column(name = "batch_number", nullable = false)
    private String batchNumber;
    @Column(nullable = false)
    private int quantity;
    @Column(name = "expiry_date", nullable = false)
    private LocalDate expiryDate;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "store_id")
    private Store store;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Medicine getMedicine() { return medicine; }
    public void setMedicine(Medicine medicine) { this.medicine = medicine; }
    public String getBatchNumber() { return batchNumber; }
    public void setBatchNumber(String batchNumber) { this.batchNumber = batchNumber; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public Store getStore() { return store; }
    public void setStore(Store store) { this.store = store; }
}
