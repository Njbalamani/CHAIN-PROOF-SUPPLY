package com.chainproof.controller;

import com.chainproof.dto.SupplyChainDtos;
import com.chainproof.service.SupplyChainService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products/{publicId}")
@Tag(name = "Supply Chain")
public class SupplyChainController {

    private final SupplyChainService supplyChainService;

    public SupplyChainController(SupplyChainService supplyChainService) {
        this.supplyChainService = supplyChainService;
    }

    @GetMapping("/events")
    @Operation(summary = "Get the supply chain event timeline for a product")
    public List<SupplyChainDtos.SupplyChainEventDto> timeline(@PathVariable String publicId) {
        return supplyChainService.timeline(publicId);
    }

    @PostMapping("/events")
    @Operation(summary = "Record a supply chain lifecycle event")
    public ResponseEntity<SupplyChainDtos.SupplyChainEventDto> recordEvent(
            @PathVariable String publicId,
            @Valid @RequestBody SupplyChainDtos.RecordEventRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(supplyChainService.recordEvent(publicId, request));
    }

    @GetMapping("/custody-transfers")
    @Operation(summary = "List custody transfers for a product")
    public List<SupplyChainDtos.CustodyTransferDto> custodyTransfers(@PathVariable String publicId) {
        return supplyChainService.custodyTransfers(publicId);
    }

    @PostMapping("/custody-transfers")
    @Operation(summary = "Transfer custody of a product to another organization")
    public ResponseEntity<SupplyChainDtos.CustodyTransferDto> transferCustody(
            @PathVariable String publicId,
            @Valid @RequestBody SupplyChainDtos.TransferCustodyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(supplyChainService.transferCustody(publicId, request));
    }
}
