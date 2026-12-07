package com.chainproof.dto;

import com.chainproof.domain.Shipment;
import com.chainproof.domain.ShipmentEvent;
import com.chainproof.domain.enums.ShipmentStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ShipmentDtos {

    private ShipmentDtos() {
    }

    public record CreateShipmentRequest(
            String productPublicId,
            Long batchId,
            Long originOrgId,
            Long destinationOrgId,
            @Size(max = 200) String carrierName,
            @Size(max = 120) String carrierReference,
            @Size(max = 250) String originLocation,
            @Size(max = 250) String destinationLocation,
            LocalDate expectedDeliveryDate,
            @Min(1) Integer quantity,
            @Size(max = 1000) String notes,
            @Size(max = 80) String trackingNumber
    ) {
    }

    public record UpdateShipmentStatusRequest(
            @NotNull ShipmentStatus status,
            @Size(max = 250) String location,
            @Size(max = 1000) String description,
            Double latitude,
            Double longitude,
            @Size(max = 500) String delayReason
    ) {
    }

    public record AddShipmentEventRequest(
            @NotBlank @Size(max = 40) String eventType,
            @Size(max = 250) String location,
            @Size(max = 1000) String description,
            Double latitude,
            Double longitude,
            Instant eventTimestamp
    ) {
    }

    public record ShipmentDto(
            Long id,
            String trackingNumber,
            Long productId,
            String productPublicId,
            String productName,
            Long originOrgId,
            String originOrgName,
            Long destinationOrgId,
            String destinationOrgName,
            String carrierName,
            String carrierReference,
            String originLocation,
            String destinationLocation,
            String status,
            Instant dispatchDate,
            LocalDate expectedDeliveryDate,
            Instant actualDeliveryDate,
            Integer quantity,
            String delayReason,
            String notes,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static ShipmentDto from(Shipment s) {
            return new ShipmentDto(
                    s.getId(),
                    s.getTrackingNumber(),
                    s.getProduct() != null ? s.getProduct().getId() : null,
                    s.getProduct() != null ? s.getProduct().getPublicId() : null,
                    s.getProduct() != null ? s.getProduct().getName() : null,
                    s.getOriginOrg() != null ? s.getOriginOrg().getId() : null,
                    s.getOriginOrg() != null ? s.getOriginOrg().getName() : null,
                    s.getDestinationOrg() != null ? s.getDestinationOrg().getId() : null,
                    s.getDestinationOrg() != null ? s.getDestinationOrg().getName() : null,
                    s.getCarrierName(),
                    s.getCarrierReference(),
                    s.getOriginLocation(),
                    s.getDestinationLocation(),
                    s.getStatus().name(),
                    s.getDispatchDate(),
                    s.getExpectedDeliveryDate(),
                    s.getActualDeliveryDate(),
                    s.getQuantity(),
                    s.getDelayReason(),
                    s.getNotes(),
                    s.getCreatedAt(),
                    s.getUpdatedAt()
            );
        }
    }

    public record ShipmentEventDto(
            Long id,
            Long shipmentId,
            String eventType,
            String location,
            Instant eventTimestamp,
            String description,
            Double latitude,
            Double longitude,
            String recordedBy
    ) {
        public static ShipmentEventDto from(ShipmentEvent e) {
            return new ShipmentEventDto(
                    e.getId(),
                    e.getShipment().getId(),
                    e.getEventType(),
                    e.getLocation(),
                    e.getEventTimestamp(),
                    e.getDescription(),
                    e.getLatitude(),
                    e.getLongitude(),
                    e.getRecordedBy() != null ? e.getRecordedBy().getEmail() : null
            );
        }
    }

    public record ShipmentDetailDto(
            ShipmentDto shipment,
            List<ShipmentEventDto> events
    ) {
    }
}
