package com.chainproof.controller;

import com.chainproof.common.PageResponse;
import com.chainproof.domain.enums.SupplierStatus;
import com.chainproof.dto.SupplierDtos;
import com.chainproof.service.SupplierService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
@Tag(name = "Suppliers & Procurement")
public class SupplierController {

    private final SupplierService supplierService;

    public SupplierController(SupplierService supplierService) {
        this.supplierService = supplierService;
    }

    @GetMapping("/suppliers")
    @Operation(summary = "List suppliers")
    public PageResponse<SupplierDtos.SupplierDto> listSuppliers(
            @RequestParam(required = false) SupplierStatus status,
            @RequestParam(required = false, name = "q") String query,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return supplierService.listSuppliers(status, query, pageable);
    }

    @GetMapping("/suppliers/{id}")
    @Operation(summary = "Get a supplier")
    public SupplierDtos.SupplierDto getSupplier(@PathVariable Long id) {
        return supplierService.getSupplier(id);
    }

    @PostMapping("/suppliers")
    @Operation(summary = "Create a supplier")
    public ResponseEntity<SupplierDtos.SupplierDto> createSupplier(
            @Valid @RequestBody SupplierDtos.CreateSupplierRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(supplierService.createSupplier(request));
    }

    @PostMapping("/suppliers/{id}/verify")
    @Operation(summary = "Verify a supplier")
    public SupplierDtos.SupplierDto verifySupplier(@PathVariable Long id) {
        return supplierService.verifySupplier(id);
    }

    @GetMapping("/suppliers/{id}/performance")
    @Operation(summary = "Get supplier performance metrics")
    public SupplierDtos.SupplierPerformanceDto performance(@PathVariable Long id) {
        return supplierService.performance(id);
    }

    @GetMapping("/raw-materials")
    @Operation(summary = "List raw materials, optionally by supplier")
    public List<SupplierDtos.RawMaterialDto> listMaterials(
            @RequestParam(required = false) Long supplierId) {
        return supplierService.listRawMaterials(supplierId);
    }

    @PostMapping("/raw-materials")
    @Operation(summary = "Create a raw material")
    public ResponseEntity<SupplierDtos.RawMaterialDto> createMaterial(
            @Valid @RequestBody SupplierDtos.CreateRawMaterialRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(supplierService.createRawMaterial(request));
    }

    @GetMapping("/purchase-orders")
    @Operation(summary = "List purchase orders")
    public List<SupplierDtos.PurchaseOrderDto> listPurchaseOrders() {
        return supplierService.listPurchaseOrders();
    }

    @PostMapping("/purchase-orders")
    @Operation(summary = "Create a purchase order")
    public ResponseEntity<SupplierDtos.PurchaseOrderDto> createPurchaseOrder(
            @Valid @RequestBody SupplierDtos.CreatePurchaseOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(supplierService.createPurchaseOrder(request));
    }

    @PatchMapping("/purchase-orders/{poNumber}/status")
    @Operation(summary = "Update a purchase order status")
    public SupplierDtos.PurchaseOrderDto updatePurchaseOrderStatus(
            @PathVariable String poNumber,
            @Valid @RequestBody SupplierDtos.UpdatePurchaseOrderStatusRequest request) {
        return supplierService.updatePurchaseOrderStatus(poNumber, request);
    }
}
