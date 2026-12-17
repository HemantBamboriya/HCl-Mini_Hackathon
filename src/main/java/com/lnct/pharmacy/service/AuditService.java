package com.lnct.pharmacy.service;

import com.lnct.pharmacy.entity.StockLog;
import com.lnct.pharmacy.repository.StockLogRepository;
import com.lnct.pharmacy.security.StoreContext;
import java.util.List;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;

@Service
public class AuditService {

    private final StockLogRepository repo;
    private final StoreContext storeContext;

    @Autowired
    public AuditService(StockLogRepository repo, StoreContext storeContext) { this.repo = repo; this.storeContext = storeContext; }

    public void log(String action, String details) {
        String user = "system";
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a != null && a.isAuthenticated() && !(a instanceof AnonymousAuthenticationToken)) user = a.getName();
        StockLog entry=new StockLog(action, details, user);
        entry.setStore(storeContext.currentStoreOrNull());
        repo.save(entry);
    }

    public List<StockLog> recent() { Long storeId=storeContext.currentStoreIdOrNull();return storeId==null?repo.findTop100ByOrderByCreatedAtDesc():repo.findTop100ByStoreIdOrderByCreatedAtDesc(storeId); }
}
