package com.lnct.pharmacy.service;

import com.lnct.pharmacy.dto.StockLogResponse;
import com.lnct.pharmacy.entity.StockLog;
import com.lnct.pharmacy.entity.Store;
import com.lnct.pharmacy.repository.StockLogRepository;
import com.lnct.pharmacy.security.StoreContext;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final StockLogRepository repo;
    private final StoreContext storeContext;

    @Autowired
    public AuditService(StockLogRepository repo, StoreContext storeContext) { this.repo = repo; this.storeContext = storeContext; }

    @Transactional
    public void log(String action, String details) {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !a.isAuthenticated() || a instanceof AnonymousAuthenticationToken)
            throw new IllegalStateException("An authenticated store account is required to write an audit event.");
        logForStore(storeContext.requireCurrentStore(), action, details, a.getName());
    }

    @Transactional
    public void logForStore(Store store, String action, String details, String performedBy) {
        if (store == null || store.getId() == null)
            throw new IllegalArgumentException("A persisted medical store is required for an audit event.");
        StockLog entry = new StockLog(action, details, performedBy);
        entry.setStore(store);
        repo.save(entry);
    }

    @Transactional
    public void logForStore(Store store, String action, String details) {
        logForStore(store, action, details, "system");
    }

    @Transactional(readOnly = true)
    public List<StockLogResponse> recent() {
        Long storeId = storeContext.currentStoreIdOrNull();
        if (storeId == null) throw new IllegalStateException("An authenticated medical store is required to read audit events.");
        return repo.findLatestByStoreId(storeId, PageRequest.of(0, 100)).stream()
                .map(StockLogResponse::from).toList();
    }
}
