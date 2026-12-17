package com.lnct.pharmacy.controller;

import com.lnct.pharmacy.dto.SaleRequest;
import com.lnct.pharmacy.dto.SaleResponse;
import com.lnct.pharmacy.service.SaleService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sales")
public class SaleController {

    private final SaleService saleService;

    @Autowired
    public SaleController(SaleService saleService) { this.saleService = saleService; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SaleResponse create(@Valid @RequestBody SaleRequest req, Principal principal) {
        return saleService.createSale(req, principal.getName());
    }

    @GetMapping("/{id}")
    public SaleResponse get(@PathVariable Long id) { return saleService.get(id); }

    @GetMapping
    public List<SaleResponse> byDate(@RequestParam(required = false)
                                     @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return saleService.forDate(date == null ? LocalDate.now() : date);
    }
}
