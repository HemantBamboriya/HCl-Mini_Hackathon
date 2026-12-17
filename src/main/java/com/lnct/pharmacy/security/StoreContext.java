package com.lnct.pharmacy.security;

import com.lnct.pharmacy.entity.Admin;
import com.lnct.pharmacy.entity.Store;
import com.lnct.pharmacy.repository.AdminRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Resolves the tenant from the current authenticated email on every service call. */
@Service
public class StoreContext {
    private final AdminRepository admins;

    public StoreContext(AdminRepository admins) { this.admins = admins; }

    @Transactional(readOnly = true)
    public Admin currentAdminOrNull() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) return null;

        String authenticatedEmail = authentication.getName();
        return admins.findByEmailIgnoreCase(authenticatedEmail)
                .or(() -> admins.findByUsername(authenticatedEmail))
                .orElseThrow(() -> new IllegalStateException("Authenticated account was not found."));
    }

    @Transactional(readOnly = true)
    public Store currentStoreOrNull() {
        Admin admin = currentAdminOrNull();
        if (admin == null) return null;
        if (admin.getStore() == null) throw new IllegalStateException("Authenticated account has no medical store.");
        return admin.getStore();
    }

    public Store requireCurrentStore() {
        Store store = currentStoreOrNull();
        if (store == null) throw new IllegalStateException("A signed-in store account is required.");
        return store;
    }

    public Long currentStoreIdOrNull() {
        Store store = currentStoreOrNull();
        return store == null ? null : store.getId();
    }
}
