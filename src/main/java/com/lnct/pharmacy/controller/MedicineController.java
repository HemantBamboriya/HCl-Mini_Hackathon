package com.lnct.pharmacy.controller;

import com.lnct.pharmacy.dto.*;
import com.lnct.pharmacy.service.StockService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/medicines")
public class MedicineController {

    private final StockService stockService;

    @Autowired
    public MedicineController(StockService stockService) { this.stockService = stockService; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MedicineResponse create(@Valid @RequestBody MedicineRequest req) { return stockService.create(req); }

    @GetMapping
    public List<MedicineResponse> list(@RequestParam(required = false) String search,
                                       @RequestParam(required = false) String category) {
        return stockService.list(search, category);
    }

    @GetMapping("/{id}")
    public MedicineResponse get(@PathVariable Long id) { return stockService.get(id); }

    @PutMapping("/{id}")
    public MedicineResponse update(@PathVariable Long id, @Valid @RequestBody MedicineRequest req) {
        return stockService.update(id, req);
    }

    @PostMapping("/{id}/batches")
    @ResponseStatus(HttpStatus.CREATED)
    public BatchResponse addBatch(@PathVariable Long id, @Valid @RequestBody BatchRequest req) {
        return stockService.addBatch(id, req);
    }

    @GetMapping("/{id}/batches")
    public List<BatchResponse> batches(@PathVariable Long id) { return stockService.batches(id); }

    @GetMapping("/{id}/substitutes")
    public List<MedicineResponse> substitutes(@PathVariable Long id) { return stockService.substitutes(id); }

    @GetMapping("/low-stock")
    public List<MedicineResponse> lowStock() { return stockService.lowStock(); }

    @GetMapping("/expiring")
    public List<BatchResponse> expiring(@RequestParam(defaultValue = "90") int days) { return stockService.expiring(days); }

    @GetMapping("/expired")
    public List<BatchResponse> expired() { return stockService.expired(); }
}
