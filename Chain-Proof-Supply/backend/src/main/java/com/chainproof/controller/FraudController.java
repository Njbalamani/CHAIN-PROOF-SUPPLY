package com.chainproof.controller;

import com.chainproof.common.PageResponse;
import com.chainproof.domain.enums.AlertStatus;
import com.chainproof.dto.FraudDtos;
import com.chainproof.service.FraudDetectionService;
import com.chainproof.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Fraud Detection")
public class FraudController {

    private final FraudDetectionService fraudDetectionService;
    private final ProductService productService;

    public FraudController(FraudDetectionService fraudDetectionService,
                           ProductService productService) {
        this.fraudDetectionService = fraudDetectionService;
        this.productService = productService;
    }

    @GetMapping("/fraud/alerts")
    @Operation(summary = "List fraud alerts")
    public PageResponse<FraudDtos.FraudAlertDto> alerts(
            @RequestParam(required = false) AlertStatus status,
            @PageableDefault(size = 20, sort = "detectedAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return PageResponse.from(fraudDetectionService.list(status, pageable));
    }

    @PatchMapping("/fraud/alerts/{alertId}/status")
    @PreAuthorize("hasAnyRole('PLATFORM_ADMIN','ORG_ADMIN','AUDITOR')")
    @Operation(summary = "Update a fraud alert status")
    public FraudDtos.FraudAlertDto updateStatus(
            @PathVariable Long alertId,
            @Valid @RequestBody FraudDtos.UpdateFraudAlertStatusRequest request) {
        return fraudDetectionService.updateStatus(alertId, request);
    }

    @PostMapping("/fraud/scan")
    @PreAuthorize("hasAnyRole('PLATFORM_ADMIN','ORG_ADMIN','AUDITOR')")
    @Operation(summary = "Scan all products for fraud indicators")
    public FraudDtos.FraudScanResponse scan() {
        return fraudDetectionService.scanAll();
    }

    @GetMapping("/fraud/risk-summary")
    @Operation(summary = "Get the current fraud risk summary")
    public FraudDtos.RiskSummaryDto riskSummary() {
        return fraudDetectionService.riskSummary();
    }

    @GetMapping("/products/{publicId}/fraud-alerts")
    @Operation(summary = "List fraud alerts for a product")
    public List<FraudDtos.FraudAlertDto> productAlerts(@PathVariable String publicId) {
        return fraudDetectionService.forProduct(productService.requireProduct(publicId).getId());
    }
}
