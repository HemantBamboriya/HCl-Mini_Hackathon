package com.lnct.pharmacy.entity;

import jakarta.persistence.*;

/** A pharmacy tenant. Each store's operational records are isolated by store ID. */
@Entity
@Table(name = "pharmacy_store")
public class Store {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "shop_name", nullable = false, length = 120)
    private String shopName;

    protected Store() {}
    public Store(String shopName) { this.shopName = shopName; }
    public Long getId() { return id; }
    public String getShopName() { return shopName; }
}
