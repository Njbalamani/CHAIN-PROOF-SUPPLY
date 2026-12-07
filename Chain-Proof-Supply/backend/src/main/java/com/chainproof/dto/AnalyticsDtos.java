package com.chainproof.dto;

import java.time.Instant;
import java.util.List;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

public final class AnalyticsDtos {

    private AnalyticsDtos() {
    }

    public record NameCount(String name, long value) {
    }

    public record TimeSeriesPoint(String date, long count) {
    }

    @Getter
    @Setter
    @Builder
    public static class DashboardMetrics {
        private long totalProducts;
        private long totalOrganizations;
        private long verifiedOrganizations;
        private long pendingOrganizations;
        private long totalUsers;
        private long totalSuppliers;
        private long totalBatches;
        private long totalSerialNumbers;
        private long totalShipments;
        private long activeShipments;
        private long deliveredShipments;
        private long delayedShipments;
        private long verifiedProducts;
        private long suspiciousProducts;
        private long openFraudAlerts;
        private long pendingApprovals;
        private long blockchainTransactions;
        private long simulatedTransactions;
        private long confirmedTransactions;
        private long failedTransactions;
        private long totalVerifications;
        private long suspiciousVerifications;
        private double averageRiskScore;
        private List<NameCount> productsByStage;
        private List<NameCount> productsByStatus;
        private List<NameCount> shipmentStatusBreakdown;
        private List<NameCount> blockchainByType;
        private List<NameCount> riskIndicators;
        private List<TimeSeriesPoint> movementTrend;
        private Instant generatedAt;
    }
}
