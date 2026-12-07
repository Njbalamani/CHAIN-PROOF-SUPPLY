package com.chainproof.dto;

import com.chainproof.domain.VerificationRequest;
import java.time.Instant;
import java.util.List;

public final class VerificationDtos {

    private VerificationDtos() {
    }

    public record PublicTimelineItem(
            String stage,
            String location,
            Instant timestamp
    ) {
    }

    public record PublicBlockchainInfo(
            long transactionCount,
            boolean simulated,
            String latestTransactionId,
            String network,
            boolean historyVerified
    ) {
    }

    public record PublicVerificationResponse(
            String qrCode,
            String result,
            boolean authentic,
            boolean suspicious,
            String message,
            String productName,
            String category,
            String manufacturer,
            String sku,
            String productStatus,
            String currentStage,
            String manufacturingDate,
            String expiryDate,
            Instant registeredAt,
            List<PublicTimelineItem> history,
            PublicBlockchainInfo blockchain,
            int riskScore,
            List<String> alerts,
            Instant verifiedAt
    ) {
    }

    public record VerificationActivityDto(
            Long id,
            String qrCode,
            String productPublicId,
            String productName,
            String result,
            int riskScore,
            String reasons,
            String ipAddress,
            String country,
            String userAgent,
            Instant verifiedAt
    ) {
        public static VerificationActivityDto from(VerificationRequest v) {
            return new VerificationActivityDto(
                    v.getId(),
                    v.getQrCode(),
                    v.getProduct() != null ? v.getProduct().getPublicId() : null,
                    v.getProduct() != null ? v.getProduct().getName() : null,
                    v.getResult().name(),
                    v.getRiskScore(),
                    v.getReasons(),
                    v.getIpAddress(),
                    v.getCountry(),
                    v.getUserAgent(),
                    v.getVerifiedAt()
            );
        }
    }

    public record VerificationStatsDto(
            long totalVerifications,
            long authentic,
            long suspicious,
            long notFound,
            long last24Hours
    ) {
    }
}
