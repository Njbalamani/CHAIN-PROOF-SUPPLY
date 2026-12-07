package com.chainproof.domain;

import com.chainproof.domain.enums.ShipmentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "shipments", indexes = {
        @Index(name = "idx_shipment_status", columnList = "status"),
        @Index(name = "idx_shipment_product", columnList = "product_id")
})
@Getter
@Setter
@NoArgsConstructor
public class Shipment extends BaseEntity {

    @Column(name = "tracking_number", nullable = false, unique = true, length = 80)
    private String trackingNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "batch_id")
    private ProductBatch batch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "origin_org_id")
    private Organization originOrg;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destination_org_id")
    private Organization destinationOrg;

    @Column(name = "carrier_name", length = 200)
    private String carrierName;

    @Column(name = "carrier_reference", length = 120)
    private String carrierReference;

    @Column(name = "origin_location", length = 250)
    private String originLocation;

    @Column(name = "destination_location", length = 250)
    private String destinationLocation;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private ShipmentStatus status = ShipmentStatus.CREATED;

    @Column(name = "dispatch_date")
    private Instant dispatchDate;

    @Column(name = "expected_delivery_date")
    private LocalDate expectedDeliveryDate;

    @Column(name = "actual_delivery_date")
    private Instant actualDeliveryDate;

    @Column(name = "quantity")
    private Integer quantity;

    @Column(name = "delay_reason", length = 500)
    private String delayReason;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "last_latitude")
    private Double lastLatitude;

    @Column(name = "last_longitude")
    private Double lastLongitude;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;
}
