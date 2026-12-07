package com.chainproof.dto;

import com.chainproof.domain.Product;
import com.chainproof.domain.ProductBatch;
import com.chainproof.domain.ProductCategory;
import com.chainproof.domain.ProductSerialNumber;
import com.chainproof.domain.QRIdentifier;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ProductDtos {

    private ProductDtos() {
    }

    public record CreateCategoryRequest(
            @NotBlank @Size(max = 150) String name,
            @Size(max = 1000) String description,
            Long parentId
    ) {
    }

    public record CategoryDto(
            Long id,
            String name,
            String description,
            Long parentId,
            String parentName,
            boolean active
    ) {
        public static CategoryDto from(ProductCategory c) {
            return new CategoryDto(
                    c.getId(),
                    c.getName(),
                    c.getDescription(),
                    c.getParent() != null ? c.getParent().getId() : null,
                    c.getParent() != null ? c.getParent().getName() : null,
                    c.isActive()
            );
        }
    }

    public record CreateProductRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 2000) String description,
            Long categoryId,
            @Size(max = 80) String sku,
            @Size(max = 30) String unitOfMeasure,
            String specifications,
            @Size(max = 250) String originLocation,
            @Size(max = 500) String imageUrl,
            boolean expirationApplicable,
            Integer defaultShelfLifeDays,
            Long manufacturerId
    ) {
    }

    public record UpdateProductRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 2000) String description,
            Long categoryId,
            @Size(max = 30) String unitOfMeasure,
            String specifications,
            @Size(max = 250) String originLocation,
            @Size(max = 500) String imageUrl,
            boolean expirationApplicable,
            Integer defaultShelfLifeDays
    ) {
    }

    public record ProductDto(
            Long id,
            String publicId,
            String sku,
            String name,
            String description,
            Long categoryId,
            String categoryName,
            Long manufacturerId,
            String manufacturerName,
            Long currentCustodianId,
            String currentCustodianName,
            String status,
            String unitOfMeasure,
            String specifications,
            String originLocation,
            String imageUrl,
            boolean expirationApplicable,
            Integer defaultShelfLifeDays,
            String currentStage,
            Instant registeredAt,
            Instant createdAt
    ) {
        public static ProductDto from(Product p) {
            return new ProductDto(
                    p.getId(),
                    p.getPublicId(),
                    p.getSku(),
                    p.getName(),
                    p.getDescription(),
                    p.getCategory() != null ? p.getCategory().getId() : null,
                    p.getCategory() != null ? p.getCategory().getName() : null,
                    p.getManufacturer() != null ? p.getManufacturer().getId() : null,
                    p.getManufacturer() != null ? p.getManufacturer().getName() : null,
                    p.getCurrentCustodian() != null ? p.getCurrentCustodian().getId() : null,
                    p.getCurrentCustodian() != null ? p.getCurrentCustodian().getName() : null,
                    p.getStatus().name(),
                    p.getUnitOfMeasure(),
                    p.getSpecifications(),
                    p.getOriginLocation(),
                    p.getImageUrl(),
                    p.isExpirationApplicable(),
                    p.getDefaultShelfLifeDays(),
                    p.getCurrentStage(),
                    p.getRegisteredAt(),
                    p.getCreatedAt()
            );
        }
    }

    public record ProductDetailDto(
            ProductDto product,
            List<BatchDto> batches,
            List<SerialDto> serials,
            List<SupplyChainDtos.SupplyChainEventDto> timeline,
            List<QrDto> qrCodes
    ) {
    }

    public record CreateBatchRequest(
            @Size(max = 100) String batchCode,
            LocalDate productionDate,
            LocalDate expiryDate,
            @Min(1) @Max(10_000_000) int quantity,
            @Size(max = 1000) String notes
    ) {
    }

    public record BatchDto(
            Long id,
            String batchCode,
            Long productId,
            String productPublicId,
            String productName,
            Long manufacturerId,
            String manufacturerName,
            LocalDate productionDate,
            LocalDate expiryDate,
            int quantity,
            int remainingQuantity,
            String status,
            String notes,
            Instant createdAt
    ) {
        public static BatchDto from(ProductBatch b) {
            return new BatchDto(
                    b.getId(),
                    b.getBatchCode(),
                    b.getProduct().getId(),
                    b.getProduct().getPublicId(),
                    b.getProduct().getName(),
                    b.getManufacturer() != null ? b.getManufacturer().getId() : null,
                    b.getManufacturer() != null ? b.getManufacturer().getName() : null,
                    b.getProductionDate(),
                    b.getExpiryDate(),
                    b.getQuantity(),
                    b.getRemainingQuantity(),
                    b.getStatus(),
                    b.getNotes(),
                    b.getCreatedAt()
            );
        }

        public static BatchDto summary(ProductBatch b) {
            return from(b);
        }
    }

    public record AssignSerialRequest(
            @Min(1) @Max(1000) int count,
            @Size(max = 40) String prefix,
            Long batchId
    ) {
    }

    public record SerialDto(
            Long id,
            String serialNumber,
            Long productId,
            String productPublicId,
            Long batchId,
            String batchCode,
            String status,
            Instant assignedAt,
            Instant createdAt
    ) {
        public static SerialDto from(ProductSerialNumber s) {
            return new SerialDto(
                    s.getId(),
                    s.getSerialNumber(),
                    s.getProduct().getId(),
                    s.getProduct().getPublicId(),
                    s.getBatch() != null ? s.getBatch().getId() : null,
                    s.getBatch() != null ? s.getBatch().getBatchCode() : null,
                    s.getStatus(),
                    s.getAssignedAt(),
                    s.getCreatedAt()
            );
        }
    }

    public record GenerateQrRequest(
            Long batchId,
            Long serialId
    ) {
    }

    public record QrDto(
            Long id,
            String code,
            Long productId,
            String productPublicId,
            Long batchId,
            String batchCode,
            Long serialId,
            String serialNumber,
            String verificationUrl,
            String imageDataUri,
            boolean active,
            Instant createdAt
    ) {
        public static QrDto from(QRIdentifier qr) {
            return new QrDto(
                    qr.getId(),
                    qr.getCode(),
                    qr.getProduct().getId(),
                    qr.getProduct().getPublicId(),
                    qr.getBatch() != null ? qr.getBatch().getId() : null,
                    qr.getBatch() != null ? qr.getBatch().getBatchCode() : null,
                    qr.getSerial() != null ? qr.getSerial().getId() : null,
                    qr.getSerial() != null ? qr.getSerial().getSerialNumber() : null,
                    qr.getVerificationUrl(),
                    qr.getImageDataUri(),
                    qr.isActive(),
                    qr.getCreatedAt()
            );
        }
    }
}
