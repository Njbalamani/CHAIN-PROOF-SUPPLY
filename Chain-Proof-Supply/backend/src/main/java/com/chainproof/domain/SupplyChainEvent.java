package com.chainproof.domain;

import com.chainproof.domain.enums.LifecycleStage;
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
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "supply_chain_events", indexes = {
        @Index(name = "idx_sce_product", columnList = "product_id"),
        @Index(name = "idx_sce_stage", columnList = "stage")
})
@Getter
@Setter
@NoArgsConstructor
public class SupplyChainEvent extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "batch_id")
    private ProductBatch batch;

    @Enumerated(EnumType.STRING)
    @Column(name = "stage", nullable = false, length = 40)
    private LifecycleStage stage;

    @Column(name = "sequence_number", nullable = false)
    private int sequenceNumber;

    @Column(name = "previous_location", length = 250)
    private String previousLocation;

    @Column(name = "new_location", length = 250)
    private String newLocation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsible_org_id")
    private Organization responsibleOrg;

    @Column(name = "event_timestamp", nullable = false)
    private Instant eventTimestamp = Instant.now();

    @Column(name = "metadata", columnDefinition = "text")
    private String metadata;

    @Column(name = "notes", length = 1500)
    private String notes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "blockchain_transaction_id")
    private BlockchainTransaction blockchainTransaction;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by")
    private User recordedBy;
}
