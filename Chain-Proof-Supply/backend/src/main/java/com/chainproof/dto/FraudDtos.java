package com.chainproof.dto;

import com.chainproof.domain.FraudAlert;
import com.chainproof.domain.enums.AlertStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class FraudDtos {

    private FraudDtos() {
    }

    public record FraudAlertDto(
            Long id,
            String fingerprint,
            String type,
            String severity,
            String status,
            Long productId,
            String productPublicId,
            String productName,
            int riskScore,
            String reasons,
            String details,
            Instant detectedAt,
            Instant acknowledgedAt,
            Instant resolvedAt,
            String resolvedBy,
            String resolutionNotes
    ) {
        public static FraudAlertDto from(FraudAlert a) {
            return new FraudAlertDto(
                    a.getId(),
                    a.getFingerprint(),
                    a.getType(),
                    a.getSeverity().name(),
                    a.getStatus().name(),
                    a.getProduct() != null ? a.getProduct().getId() : null,
                    a.getProduct() != null ? a.getProduct().getPublicId() : null,
                    a.getProduct() != null ? a.getProduct().getName() : null,
                    a.getRiskScore(),
                    a.getReasons(),
                    a.getDetails(),
                    a.getDetectedAt(),
                    a.getAcknowledgedAt(),
                    a.getResolvedAt(),
                    a.getResolvedBy(),
                    a.getResolutionNotes()
            );
        }
    }

    public record UpdateFraudAlertStatusRequest(
            @NotNull AlertStatus status,
            @Size(max = 1500) String notes
    ) {
    }

    public record FraudScanResponse(
            int productsScanned,
            int alertsCreated,
            int alertsExisting,
            List<FraudAlertDto> alerts
    ) {
    }

    public record RiskSummaryDto(
            long openAlerts,
            long criticalAlerts,
            long highAlerts,
            long mediumAlerts,
            long lowAlerts,
            double averageRiskScore
    ) {
    }
}
