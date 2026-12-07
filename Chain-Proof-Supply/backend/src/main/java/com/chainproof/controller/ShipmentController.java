package com.chainproof.controller;

import com.chainproof.common.PageResponse;
import com.chainproof.domain.enums.ShipmentStatus;
import com.chainproof.dto.ShipmentDtos;
import com.chainproof.service.ShipmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/shipments")
@Tag(name = "Shipments")
public class ShipmentController {

    private final ShipmentService shipmentService;

    public ShipmentController(ShipmentService shipmentService) {
        this.shipmentService = shipmentService;
    }

    @GetMapping
    @Operation(summary = "List shipments")
    public PageResponse<ShipmentDtos.ShipmentDto> list(
            @RequestParam(required = false) ShipmentStatus status,
            @RequestParam(required = false, name = "q") String query,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return shipmentService.list(status, query, pageable);
    }

    @GetMapping("/{trackingNumber}")
    @Operation(summary = "Get a shipment with its event history")
    public ShipmentDtos.ShipmentDetailDto detail(@PathVariable String trackingNumber) {
        return shipmentService.detail(trackingNumber);
    }

    @PostMapping
    @Operation(summary = "Create a shipment")
    public ResponseEntity<ShipmentDtos.ShipmentDto> create(
            @Valid @RequestBody ShipmentDtos.CreateShipmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(shipmentService.create(request));
    }

    @PatchMapping("/{trackingNumber}/status")
    @Operation(summary = "Update shipment status")
    public ShipmentDtos.ShipmentDto updateStatus(
            @PathVariable String trackingNumber,
            @Valid @RequestBody ShipmentDtos.UpdateShipmentStatusRequest request) {
        return shipmentService.updateStatus(trackingNumber, request);
    }

    @PostMapping("/{trackingNumber}/events")
    @Operation(summary = "Add a shipment tracking event")
    public ResponseEntity<ShipmentDtos.ShipmentEventDto> addEvent(
            @PathVariable String trackingNumber,
            @Valid @RequestBody ShipmentDtos.AddShipmentEventRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(shipmentService.addEvent(trackingNumber, request));
    }

    @PostMapping("/detect-delays")
    @PreAuthorize("hasAnyRole('PLATFORM_ADMIN','ORG_ADMIN','AUDITOR')")
    @Operation(summary = "Run delay detection on all active shipments")
    public ResponseEntity<Void> detectDelays() {
        shipmentService.detectDelays();
        return ResponseEntity.accepted().build();
    }
}
