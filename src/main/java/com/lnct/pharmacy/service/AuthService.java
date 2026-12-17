package com.lnct.pharmacy.service;

import com.lnct.pharmacy.dto.StoreRegistrationRequest;
import com.lnct.pharmacy.dto.StoreRegistrationResponse;
import com.lnct.pharmacy.entity.Admin;
import com.lnct.pharmacy.entity.Store;
import com.lnct.pharmacy.exception.BusinessException;
import com.lnct.pharmacy.repository.AdminRepository;
import com.lnct.pharmacy.repository.StoreRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Locale;

@Service
public class AuthService {
    private final AdminRepository admins;
    private final StoreRepository stores;
    private final PasswordEncoder encoder;

    public AuthService(AdminRepository admins, StoreRepository stores, PasswordEncoder encoder) {
        this.admins=admins; this.stores=stores; this.encoder=encoder;
    }

    @Transactional
    public StoreRegistrationResponse register(StoreRegistrationRequest request) {
        String email=request.email().trim().toLowerCase(Locale.ROOT);
        if (admins.findByUsername(email).isPresent() || admins.findByEmailIgnoreCase(email).isPresent())
            throw new BusinessException("An account with this email already exists.");
        Store store=stores.save(new Store(request.shopName().trim()));
        Admin owner=admins.save(new Admin(email,email,encoder.encode(request.password()),"ADMIN",store));
        return new StoreRegistrationResponse(owner.getId(),store.getShopName(),owner.getEmail());
    }
}
