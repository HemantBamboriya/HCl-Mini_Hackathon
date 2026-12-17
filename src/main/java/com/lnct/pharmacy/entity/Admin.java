package com.lnct.pharmacy.entity;

import jakarta.persistence.*;

/** Store owner login account. The only application role is ADMIN. */
@Entity
@Table(name = "admin")
public class Admin {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true)
    private String username;
    @Column(unique = true, length = 254)
    private String email;
    @Column(nullable = false)
    private String password;
    @Column(nullable = false)
    private String role;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "store_id")
    private Store store;

    public Admin() {}
    public Admin(String username, String password, String role) {
        this.username = username; this.password = password; this.role = role;
    }
    public Admin(String username, String email, String password, String role, Store store) {
        this.username = username; this.email = email; this.password = password; this.role = role; this.store = store;
    }
    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getEmail() { return email; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public Store getStore() { return store; }
    public void setStore(Store store) { this.store = store; }
    public void setEmail(String email) { this.email = email; }
}
