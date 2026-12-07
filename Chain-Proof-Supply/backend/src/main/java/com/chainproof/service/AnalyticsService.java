package com.chainproof.service;

import com.chainproof.domain.FraudAlert;
import com.chainproof.domain.SupplyChainEvent;
import com.chainproof.domain.enums.AlertStatus;
import com.chainproof.domain.enums.BlockchainStatus;
import com.chainproof.domain.enums.OrgStatus;
import com.chainproof.domain.enums.ProductStatus;
import com.chainproof.domain.enums.ShipmentStatus;
import com.chainproof.domain.enums.VerificationResult;
import com.chainproof.dto.AnalyticsDtos;
import com.chainproof.repository.BlockchainTransactionRepository;
import com.chainproof.repository.FraudAlertRepository;
import com.chainproof.repository.OrganizationRepository;
import com.chainproof.repository.OrganizationVerificationRepository;
import com.chainproof.repository.ProductBatchRepository;
import com.chainproof.repository.ProductRepository;
import com.chainproof.repository.ProductSerialNumberRepository;
import com.chainproof.repository.ShipmentRepository;
import com.chainproof.repository.SupplierRepository;
import com.chainproof.repository.SupplyChainEventRepository;
import com.chainproof.repository.UserRepository;
import com.chainproof.repository.VerificationRequestRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsService {

    private final ProductRepository productRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationVerificationRepository verificationRepository;
    private final UserRepository userRepository;
    private final SupplierRepository supplierRepository;
    private final ProductBatchRepository batchRepository;
    private final ProductSerialNumberRepository serialRepository;
    private final ShipmentRepository shipmentRepository;
    private final FraudAlertRepository fraudAlertRepository;
    private final BlockchainTransactionRepository blockchainTransactionRepository;
    private final VerificationRequestRepository verificationRequestRepository;
    private final SupplyChainEventRepository eventRepository;
    private final FraudDetectionService fraudDetectionService;

    public AnalyticsService(ProductRepository productRepository,
                            OrganizationRepository organizationRepository,
                            OrganizationVerificationRepository verificationRepository,
                            UserRepository userRepository,
                            SupplierRepository supplierRepository,
                            ProductBatchRepository batchRepository,
                            ProductSerialNumberRepository serialRepository,
                            ShipmentRepository shipmentRepository,
                            FraudAlertRepository fraudAlertRepository,
                            BlockchainTransactionRepository blockchainTransactionRepository,
                            VerificationRequestRepository verificationRequestRepository,
                            SupplyChainEventRepository eventRepository,
                            FraudDetectionService fraudDetectionService) {
        this.productRepository = productRepository;
        this.organizationRepository = organizationRepository;
        this.verificationRepository = verificationRepository;
        this.userRepository = userRepository;
        this.supplierRepository = supplierRepository;
        this.batchRepository = batchRepository;
        this.serialRepository = serialRepository;
        this.shipmentRepository = shipmentRepository;
        this.fraudAlertRepository = fraudAlertRepository;
        this.blockchainTransactionRepository = blockchainTransactionRepository;
        this.verificationRequestRepository = verificationRequestRepository;
        this.eventRepository = eventRepository;
        this.fraudDetectionService = fraudDetectionService;
    }

    @Transactional(readOnly = true)
    public AnalyticsDtos.DashboardMetrics dashboard() {
        long activeShipments = shipmentRepository.countByStatus(ShipmentStatus.DISPATCHED)
                + shipmentRepository.countByStatus(ShipmentStatus.IN_TRANSIT)
                + shipmentRepository.countByStatus(ShipmentStatus.DELAYED);

        List<FraudAlert> openAlerts =
                fraudAlertRepository.findByStatusOrderByDetectedAtDesc(AlertStatus.OPEN);
        double avgRisk = openAlerts.stream().mapToInt(FraudAlert::getRiskScore).average().orElse(0);

        return AnalyticsDtos.DashboardMetrics.builder()
                .totalProducts(productRepository.count())
                .totalOrganizations(organizationRepository.count())
                .verifiedOrganizations(organizationRepository.countByStatus(OrgStatus.VERIFIED))
                .pendingOrganizations(organizationRepository.countByStatus(OrgStatus.PENDING))
                .totalUsers(userRepository.count())
                .totalSuppliers(supplierRepository.count())
                .totalBatches(batchRepository.count())
                .totalSerialNumbers(serialRepository.count())
                .totalShipments(shipmentRepository.count())
                .activeShipments(activeShipments)
                .deliveredShipments(shipmentRepository.countByStatus(ShipmentStatus.DELIVERED))
                .delayedShipments(shipmentRepository.countByStatus(ShipmentStatus.DELAYED))
                .verifiedProducts(productRepository.countByStatus(ProductStatus.VERIFIED))
                .suspiciousProducts(fraudAlertRepository.countDistinctProductsByStatus(AlertStatus.OPEN))
                .openFraudAlerts(fraudAlertRepository.countByStatus(AlertStatus.OPEN))
                .pendingApprovals(verificationRepository.countByStatus(OrgStatus.PENDING))
                .blockchainTransactions(blockchainTransactionRepository.count())
                .simulatedTransactions(blockchainTransactionRepository.countBySimulated(true))
                .confirmedTransactions(blockchainTransactionRepository.countByStatus(BlockchainStatus.CONFIRMED))
                .failedTransactions(blockchainTransactionRepository.countByStatus(BlockchainStatus.FAILED))
                .totalVerifications(verificationRequestRepository.count())
                .suspiciousVerifications(verificationRequestRepository.countByResult(VerificationResult.SUSPICIOUS))
                .averageRiskScore(Math.round(avgRisk * 100.0) / 100.0)
                .productsByStage(nameCounts(eventRepository.countGroupedByStage()))
                .productsByStatus(nameCounts(productRepository.countGroupedByStatus()))
                .shipmentStatusBreakdown(nameCounts(shipmentRepository.countGroupedByStatus()))
                .blockchainByType(nameCounts(blockchainTransactionRepository.countGroupedByType()))
                .riskIndicators(riskIndicators())
                .movementTrend(movementTrend())
                .generatedAt(Instant.now())
                .build();
    }

    private List<AnalyticsDtos.NameCount> riskIndicators() {
        return fraudDetectionService.alertTypeBreakdown().entrySet().stream()
                .map(e -> new AnalyticsDtos.NameCount(e.getKey(), e.getValue()))
                .toList();
    }

    private List<AnalyticsDtos.TimeSeriesPoint> movementTrend() {
        int days = 14;
        LocalDate start = LocalDate.now(ZoneOffset.UTC).minusDays(days - 1L);
        Instant from = start.atStartOfDay(ZoneOffset.UTC).toInstant();
        List<SupplyChainEvent> events = eventRepository.findByEventTimestampAfter(from);
        Map<LocalDate, Long> counts = new LinkedHashMap<>();
        for (int i = 0; i < days; i++) {
            counts.put(start.plusDays(i), 0L);
        }
        for (SupplyChainEvent event : events) {
            if (event.getEventTimestamp() == null) {
                continue;
            }
            LocalDate date = event.getEventTimestamp().atZone(ZoneOffset.UTC).toLocalDate();
            counts.computeIfPresent(date, (k, v) -> v + 1);
        }
        List<AnalyticsDtos.TimeSeriesPoint> points = new ArrayList<>();
        counts.forEach((date, count) ->
                points.add(new AnalyticsDtos.TimeSeriesPoint(date.toString(), count)));
        return points;
    }

    private List<AnalyticsDtos.NameCount> nameCounts(List<Object[]> rows) {
        List<AnalyticsDtos.NameCount> result = new ArrayList<>();
        for (Object[] row : rows) {
            String name = row[0] instanceof Enum<?> e ? e.name() : String.valueOf(row[0]);
            long value = row[1] instanceof Number n ? n.longValue() : 0L;
            result.add(new AnalyticsDtos.NameCount(name, value));
        }
        result.sort((a, b) -> Long.compare(b.value(), a.value()));
        return result;
    }
}
