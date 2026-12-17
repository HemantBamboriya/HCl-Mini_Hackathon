package com.lnct.pharmacy.controller;

import com.lnct.pharmacy.dto.StoreRegistrationRequest;
import com.lnct.pharmacy.dto.StoreSummary;
import com.lnct.pharmacy.dto.StoreRegistrationResponse;
import com.lnct.pharmacy.entity.Admin;
import com.lnct.pharmacy.entity.Store;
import com.lnct.pharmacy.security.StoreContext;
import com.lnct.pharmacy.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AuthService authService;
    private final StoreContext storeContext;
    public AuthController(AuthService authService, StoreContext storeContext){this.authService=authService;this.storeContext=storeContext;}

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public StoreRegistrationResponse register(@Valid @RequestBody StoreRegistrationRequest request){return authService.register(request);}

    @GetMapping("/store/current")
    public StoreSummary currentStore(){
        Admin admin=storeContext.currentAdminOrNull();
        Store store=storeContext.requireCurrentStore();
        return new StoreSummary(store.getShopName(),admin.getEmail());
    }
}
