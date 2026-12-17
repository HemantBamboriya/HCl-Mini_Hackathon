package com.lnct.pharmacy.controller;

import com.lnct.pharmacy.dto.AlertSummaryResponse;
import com.lnct.pharmacy.service.AlertService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {
    private final AlertService alertService;

    public AlertController(AlertService alertService) { this.alertService = alertService; }

    @GetMapping
    public AlertSummaryResponse currentStoreAlerts() { return alertService.currentStoreAlerts(); }
}
