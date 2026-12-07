package com.chainproof.dto;

import com.chainproof.domain.PurchaseOrder;
import com.chainproof.domain.RawMaterial;
import com.chainproof.domain.Supplier;
import com.chainproof.domain.enums.PurchaseOrderStatus;
import com.chainproof.domain.enums.SupplierStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class SupplierDtos {

    private SupplierDtos() {
    }

    public record CreateSupplierRequest(
            @NotBlank @Size(max = 200) String name,
            Long organizationId,
            @Email @Size(max = 200) String contactEmail,
            @Size(max = 50) String contactPhone,
            @Size(max = 150) String materialCategory,
            @Size(max = 500) String address
    ) {
    }

    public record SupplierDto(
            Long id,
            String name,
            Long organizationId,
            String status,
            String contactEmail,
            String contactPhone,
            String materialCategory,
            String address,
            BigDecimal rating,
            BigDecimal onTimeDeliveryRate,
            long totalOrders,
            Instant verifiedAt,
            Instant createdAt
    ) {
        public static SupplierDto from(Supplier s) {
            return new SupplierDto(
                    s.getId(),
                    s.getName(),
                    s.getOrganization() != null ? s.getOrganization().getId() : null,
                    s.getStatus().name(),
                    s.getContactEmail(),
                    s.getContactPhone(),
                    s.getMaterialCategory(),
                    s.getAddress(),
                    s.getRating(),
                    s.getOnTimeDeliveryRate(),
                    s.getTotalOrders(),
                    s.getVerifiedAt(),
                    s.getCreatedAt()
            );
        }
    }

    public record SupplierPerformanceDto(
            Long supplierId,
            String supplierName,
            long totalOrders,
            long receivedOrders,
            long onTimeOrders,
            double onTimeDeliveryRate,
            String status
    ) {
    }

    public record CreateRawMaterialRequest(
            @Size(max = 80) String code,
            @NotBlank @Size(max = 200) String name,
            @Size(max = 1500) String description,
            @Size(max = 120) String originCountry,
            @Size(max = 120) String originRegion,
            Long supplierId,
            @Size(max = 30) String unit,
            @Size(max = 60) String hazardClass,
            String specifications
    ) {
    }

    public record RawMaterialDto(
            Long id,
            String code,
            String name,
            String description,
            String originCountry,
            String originRegion,
            Long supplierId,
            String supplierName,
            String unit,
            String hazardClass,
            String specifications,
            Instant createdAt
    ) {
        public static RawMaterialDto from(RawMaterial m) {
            return new RawMaterialDto(
                    m.getId(),
                    m.getCode(),
                    m.getName(),
                    m.getDescription(),
                    m.getOriginCountry(),
                    m.getOriginRegion(),
                    m.getSupplier() != null ? m.getSupplier().getId() : null,
                    m.getSupplier() != null ? m.getSupplier().getName() : null,
                    m.getUnit(),
                    m.getHazardClass(),
                    m.getSpecifications(),
                    m.getCreatedAt()
            );
        }
    }

    public record CreatePurchaseOrderRequest(
            @Size(max = 80) String poNumber,
            Long supplierId,
            Long materialId,
            Long buyerOrganizationId,
            LocalDate orderDate,
            LocalDate expectedDate,
            BigDecimal totalAmount,
            @Size(max = 10) String currency,
            BigDecimal quantity,
            @Size(max = 1000) String notes
    ) {
    }

    public record UpdatePurchaseOrderStatusRequest(
            @NotNull PurchaseOrderStatus status,
            LocalDate receivedDate
    ) {
    }

    public record PurchaseOrderDto(
            Long id,
            String poNumber,
            Long supplierId,
            String supplierName,
            Long buyerOrganizationId,
            String buyerOrganizationName,
            String status,
            LocalDate orderDate,
            LocalDate expectedDate,
            LocalDate receivedDate,
            BigDecimal totalAmount,
            String currency,
            Long materialId,
            String materialName,
            BigDecimal quantity,
            String notes,
            Instant createdAt
    ) {
        public static PurchaseOrderDto from(PurchaseOrder po) {
            return new PurchaseOrderDto(
                    po.getId(),
                    po.getPoNumber(),
                    po.getSupplier() != null ? po.getSupplier().getId() : null,
                    po.getSupplier() != null ? po.getSupplier().getName() : null,
                    po.getBuyerOrganization() != null ? po.getBuyerOrganization().getId() : null,
                    po.getBuyerOrganization() != null ? po.getBuyerOrganization().getName() : null,
                    po.getStatus().name(),
                    po.getOrderDate(),
                    po.getExpectedDate(),
                    po.getReceivedDate(),
                    po.getTotalAmount(),
                    po.getCurrency(),
                    po.getMaterial() != null ? po.getMaterial().getId() : null,
                    po.getMaterial() != null ? po.getMaterial().getName() : null,
                    po.getQuantity(),
                    po.getNotes(),
                    po.getCreatedAt()
            );
        }
    }
}
