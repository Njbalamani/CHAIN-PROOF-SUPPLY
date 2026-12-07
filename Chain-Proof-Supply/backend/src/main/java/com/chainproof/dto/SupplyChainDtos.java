package com.chainproof.dto;

import com.chainproof.domain.CustodyTransfer;
import com.chainproof.domain.SupplyChainEvent;
import com.chainproof.domain.enums.LifecycleStage;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class SupplyChainDtos {

    private SupplyChainDtos() {
    }

    public record RecordEventRequest(
            @NotNull LifecycleStage stage,
            Long batchId,
            @Size(max = 250) String previousLocation,
            @Size(max = 250) String newLocation,
            Long responsibleOrgId,
            String metadata,
            @Size(max = 1500) String notes,
            Instant eventTimestamp
    ) {
    }

    public record SupplyChainEventDto(
            Long id,
            Long productId,
            String productPublicId,
            String productName,
            Long batchId,
            String batchCode,
            String stage,
            int sequenceNumber,
            String previousLocation,
            String newLocation,
            Long responsibleOrgId,
            String responsibleOrgName,
            Instant eventTimestamp,
            String metadata,
            String notes,
            String blockchainTxId,
            String blockchainStatus,
            boolean simulated,
            String recordedBy,
            Instant createdAt
    ) {
        public static SupplyChainEventDto from(SupplyChainEvent e) {
            return new SupplyChainEventDto(
                    e.getId(),
                    e.getProduct().getId(),
                    e.getProduct().getPublicId(),
                    e.getProduct().getName(),
                    e.getBatch() != null ? e.getBatch().getId() : null,
                    e.getBatch() != null ? e.getBatch().getBatchCode() : null,
                    e.getStage().name(),
                    e.getSequenceNumber(),
                    e.getPreviousLocation(),
                    e.getNewLocation(),
                    e.getResponsibleOrg() != null ? e.getResponsibleOrg().getId() : null,
                    e.getResponsibleOrg() != null ? e.getResponsibleOrg().getName() : null,
                    e.getEventTimestamp(),
                    e.getMetadata(),
                    e.getNotes(),
                    e.getBlockchainTransaction() != null ? e.getBlockchainTransaction().getTxId() : null,
                    e.getBlockchainTransaction() != null ? e.getBlockchainTransaction().getStatus().name() : null,
                    e.getBlockchainTransaction() != null && e.getBlockchainTransaction().isSimulated(),
                    e.getRecordedBy() != null ? e.getRecordedBy().getEmail() : null,
                    e.getCreatedAt()
            );
        }
    }

    public record TransferCustodyRequest(
            @NotNull Long toOrganizationId,
            Long batchId,
            @Size(max = 1000) String notes
    ) {
    }

    public record CustodyTransferDto(
            Long id,
            Long productId,
            String productPublicId,
            String productName,
            Long fromOrganizationId,
            String fromOrganizationName,
            Long toOrganizationId,
            String toOrganizationName,
            String status,
            Instant transferredAt,
            String notes,
            String blockchainTxId,
            String recordedBy
    ) {
        public static CustodyTransferDto from(CustodyTransfer t) {
            return new CustodyTransferDto(
                    t.getId(),
                    t.getProduct().getId(),
                    t.getProduct().getPublicId(),
                    t.getProduct().getName(),
                    t.getFromOrganization() != null ? t.getFromOrganization().getId() : null,
                    t.getFromOrganization() != null ? t.getFromOrganization().getName() : null,
                    t.getToOrganization() != null ? t.getToOrganization().getId() : null,
                    t.getToOrganization() != null ? t.getToOrganization().getName() : null,
                    t.getStatus(),
                    t.getTransferredAt(),
                    t.getNotes(),
                    t.getBlockchainTransaction() != null ? t.getBlockchainTransaction().getTxId() : null,
                    t.getRecordedBy() != null ? t.getRecordedBy().getEmail() : null
            );
        }
    }
}
