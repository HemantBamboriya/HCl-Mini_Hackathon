package com.lnct.pharmacy.service;

import com.lnct.pharmacy.entity.StockLog;
import com.lnct.pharmacy.repository.StockLogRepository;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class AuditService {

    private final StockLogRepository repo;

    @Autowired
    public AuditService(StockLogRepository repo) { this.repo = repo; }

    public void log(String action, String details) {
        String user = "system";
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a != null && a.isAuthenticated() && !(a instanceof AnonymousAuthenticationToken)) user = a.getName();
        repo.save(new StockLog(action, details, user));
    }

    public List<StockLog> recent() { return repo.findTop100ByOrderByCreatedAtDesc(); }
}
