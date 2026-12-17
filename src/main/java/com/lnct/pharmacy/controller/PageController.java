package com.lnct.pharmacy.controller;

import com.lnct.pharmacy.service.SaleService;
import com.lnct.pharmacy.security.StoreContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Serves the Thymeleaf pages. The pages load their data from the REST API. */
@Controller
public class PageController {

    private final SaleService saleService;
    private final StoreContext storeContext;

    @Autowired
    public PageController(SaleService saleService, StoreContext storeContext) {
        this.saleService = saleService;
        this.storeContext = storeContext;
    }

    @GetMapping("/login") public String login() { return "login"; }
    @GetMapping("/register") public String register() { return "register"; }
    @GetMapping("/") public String dashboard() { return "dashboard"; }
    @GetMapping("/medicines") public String medicines() { return "medicines"; }
    @GetMapping("/sell") public String sell() { return "sell"; }
    @GetMapping("/reports") public String reports() { return "reports"; }
    @GetMapping("/alerts") public String alerts() { return "alerts"; }
    @GetMapping("/audit") public String audit() { return "audit"; }

    @GetMapping("/invoice/{id}")
    public String invoice(@PathVariable Long id, Model model) {
        model.addAttribute("sale", saleService.get(id));
        model.addAttribute("store", storeContext.requireCurrentStore());
        return "invoice";
    }
}
