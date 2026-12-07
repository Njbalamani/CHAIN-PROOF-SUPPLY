package com.chainproof.service;

import com.chainproof.blockchain.LedgerHashing;
import com.chainproof.common.exception.ResourceNotFoundException;
import com.chainproof.domain.CustodyTransfer;
import com.chainproof.domain.FraudAlert;
import com.chainproof.domain.Organization;
import com.chainproof.domain.Product;
import com.chainproof.domain.ProductBatch;
import com.chainproof.domain.ProductSerialNumber;
import com.chainproof.domain.SupplyChainEvent;
import com.chainproof.domain.enums.AlertSeverity;
import com.chainproof.domain.enums.AlertStatus;
import com.chainproof.domain.enums.LifecycleStage;
import com.chainproof.domain.enums.ProductStatus;
import com.chainproof.dto.FraudDtos;
import com.chainproof.repository.CustodyTransferRepository;
import com.chainproof.repository.FraudAlertRepository;
import com.chainproof.repository.ProductBatchRepository;
import com.chainproof.repository.ProductRepository;
import com.chainproof.repository.ProductSerialNumberRepository;
import com.chainproof.repository.SupplyChainEventRepository;
import com.chainproof.repository.VerificationRequestRepository;
import com.chainproof.security.CurrentUserService;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deterministic, rule-based counterfeit/fraud detection. Every alert is derived from
 * stored data and carries the explicit reasons that produced its risk score.
 */
@Service
public class FraudDetectionService {

    private final ProductRepository productRepository;
    private final ProductBatchRepository batchRepository;
    private final ProductSerialNumberRepository serialRepository;
    private final SupplyChainEventRepository eventRepository;
    private final CustodyTransferRepository custodyTransferRepository;
    private final VerificationRequestRepository verificationRepository;
    private final FraudAlertRepository fraudAlertRepository;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    public FraudDetectionService(ProductRepository productRepository,
                                 ProductBatchRepository batchRepository,
                                 ProductSerialNumberRepository serialRepository,
                                 SupplyChainEventRepository eventRepository,
                                 CustodyTransferRepository custodyTransferRepository,
                                 VerificationRequestRepository verificationRepository,
                                 FraudAlertRepository fraudAlertRepository,
                                 CurrentUserService currentUserService,
                                 AuditService auditService) {
        this.productRepository = productRepository;
        this.batchRepository = batchRepository;
        this.serialRepository = serialRepository;
        this.eventRepository = eventRepository;
        this.custodyTransferRepository = custodyTransferRepository;
        this.verificationRepository = verificationRepository;
        this.fraudAlertRepository = fraudAlertRepository;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    public record Trigger(String type, String reason, int weight) {
    }

    public record RiskAssessment(int score, List<String> reasons, List<Trigger> triggers) {
        public AlertSeverity severity() {
            if (score >= 80) {
                return AlertSeverity.CRITICAL;
            }
            if (score >= 60) {
                return AlertSeverity.HIGH;
            }
            if (score >= 35) {
                return AlertSeverity.MEDIUM;
            }
            if (score > 0) {
                return AlertSeverity.LOW;
            }
            return null;
        }
    }

    public RiskAssessment analyze(Product product) {
        List<Trigger> triggers = new ArrayList<>();

        if (product.getStatus() == ProductStatus.RECALLED) {
            triggers.add(new Trigger("RECALLED_PRODUCT",
                    "Product is under an active recall", 60));
        }

        List<ProductBatch> batches = batchRepository.findByProductIdOrderByCreatedAtDesc(product.getId());
        LocalDate today = LocalDate.now();
        boolean expired = batches.stream()
                .anyMatch(b -> b.getExpiryDate() != null && b.getExpiryDate().isBefore(today));
        if (expired) {
            triggers.add(new Trigger("EXPIRED_PRODUCT",
                    "One or more batches are past their expiry date", 25));
        }

        // Duplicate serial numbers (defense-in-depth; also unique-constrained at the database)
        Set<String> duplicateSerials = new HashSet<>(serialRepository.findDuplicateSerialNumbers());
        List<ProductSerialNumber> serials =
                serialRepository.findByProductIdOrderByAssignedAtAsc(product.getId());
        boolean productHasDuplicate = serials.stream()
                .anyMatch(s -> duplicateSerials.contains(s.getSerialNumber()));
        if (productHasDuplicate) {
            triggers.add(new Trigger("DUPLICATE_SERIAL_NUMBER",
                    "Duplicate serial numbers detected for this product", 45));
        }

        List<SupplyChainEvent> events =
                eventRepository.findByProductIdOrderBySequenceNumberAsc(product.getId());

        // Invalid batch references on events
        boolean invalidBatch = events.stream()
                .anyMatch(e -> e.getBatch() != null
                        && !e.getBatch().getProduct().getId().equals(product.getId()));
        if (invalidBatch) {
            triggers.add(new Trigger("INVALID_BATCH_REFERENCE",
                    "A supply chain event references a batch belonging to another product", 30));
        }

        // Unexpected movements / timestamp anomalies
        SupplyChainEvent previous = null;
        boolean unexpected = false;
        boolean timestampAnomaly = false;
        for (SupplyChainEvent event : events) {
            if (previous != null) {
                boolean allowed = previous.getStage() == event.getStage()
                        || previous.getStage().canTransitionTo(event.getStage());
                if (!allowed) {
                    unexpected = true;
                }
                if (event.getEventTimestamp() != null && previous.getEventTimestamp() != null
                        && event.getEventTimestamp().isBefore(previous.getEventTimestamp())) {
                    timestampAnomaly = true;
                }
            }
            previous = event;
        }
        if (unexpected) {
            triggers.add(new Trigger("UNEXPECTED_PRODUCT_MOVEMENT",
                    "Supply chain events do not follow a valid lifecycle sequence", 30));
        }
        if (timestampAnomaly) {
            triggers.add(new Trigger("UNEXPECTED_PRODUCT_MOVEMENT",
                    "Event timestamps are out of chronological order", 20));
        }

        // Inconsistent / missing history
        SupplyChainEvent latest = events.isEmpty() ? null : events.get(events.size() - 1);
        boolean stageMismatch = latest != null
                && product.getCurrentStage() != null
                && !product.getCurrentStage().equals(latest.getStage().name());
        if (stageMismatch) {
            triggers.add(new Trigger("INCONSISTENT_HISTORY",
                    "Product current stage does not match its most recent recorded event", 25));
        }
        boolean advancedStatus = product.getStatus() == ProductStatus.IN_TRANSIT
                || product.getStatus() == ProductStatus.IN_WAREHOUSE
                || product.getStatus() == ProductStatus.DELIVERED
                || product.getStatus() == ProductStatus.VERIFIED;
        if (events.isEmpty() && (advancedStatus || product.getCurrentStage() != null)) {
            triggers.add(new Trigger("MISSING_SUPPLY_CHAIN_EVENTS",
                    "Product has an advanced status but no recorded supply chain events", 25));
        }

        // Unauthorized custody transfer chain
        List<CustodyTransfer> transfers =
                custodyTransferRepository.findByProductIdOrderByTransferredAtDesc(product.getId());
        Organization expectedFrom = product.getManufacturer();
        boolean unauthorized = false;
        for (int i = transfers.size() - 1; i >= 0; i--) {
            CustodyTransfer transfer = transfers.get(i);
            if (expectedFrom != null && transfer.getFromOrganization() != null
                    && !expectedFrom.getId().equals(transfer.getFromOrganization().getId())) {
                unauthorized = true;
            }
            expectedFrom = transfer.getToOrganization();
        }
        if (unauthorized) {
            triggers.add(new Trigger("UNAUTHORIZED_OWNERSHIP_TRANSFER",
                    "A custody transfer was recorded by an organization that was not the custodian", 45));
        }

        // Repeated / distributed QR verification pattern
        Instant oneHourAgo = Instant.now().minus(1, ChronoUnit.HOURS);
        long recentVerifications = verificationRepository
                .countByProductIdAndVerifiedAtAfter(product.getId(), oneHourAgo);
        long distinctIps = verificationRepository
                .countDistinctIpsSince(product.getId(), oneHourAgo);
        if (recentVerifications >= 15 || (recentVerifications >= 8 && distinctIps >= 5)) {
            triggers.add(new Trigger("SUSPICIOUS_VERIFICATION_PATTERN",
                    "Unusual pattern of repeated QR verifications detected in the last hour", 20));
        }

        int score = Math.min(100, triggers.stream().mapToInt(Trigger::weight).sum());
        List<String> reasons = triggers.stream().map(Trigger::reason).distinct().toList();
        return new RiskAssessment(score, reasons, triggers);
    }

    @Transactional
    public FraudDtos.FraudScanResponse scanAll() {
        List<Product> products = productRepository.findAll();
        int created = 0;
        int existing = 0;
        List<FraudDtos.FraudAlertDto> createdAlerts = new ArrayList<>();
        for (Product product : products) {
            RiskAssessment assessment = analyze(product);
            for (Trigger trigger : assessment.triggers()) {
                String fingerprint = fingerprint(product, trigger.type());
                if (fraudAlertRepository.existsByFingerprint(fingerprint)) {
                    existing++;
                    continue;
                }
                FraudAlert alert = buildAlert(product, trigger, assessment.score(), fingerprint);
                createdAlerts.add(FraudDtos.FraudAlertDto.from(fraudAlertRepository.save(alert)));
                created++;
            }
        }
        auditService.record("FRAUD_SCAN_RUN", "FraudAlert", null,
                "Fraud scan executed across " + products.size() + " products");
        return new FraudDtos.FraudScanResponse(products.size(), created, existing, createdAlerts);
    }

    @Transactional
    public RiskAssessment scanProduct(Product product) {
        RiskAssessment assessment = analyze(product);
        for (Trigger trigger : assessment.triggers()) {
            String fingerprint = fingerprint(product, trigger.type());
            if (!fraudAlertRepository.existsByFingerprint(fingerprint)) {
                fraudAlertRepository.save(buildAlert(product, trigger, assessment.score(), fingerprint));
            }
        }
        return assessment;
    }

    @Transactional(readOnly = true)
    public Page<FraudDtos.FraudAlertDto> list(AlertStatus status, Pageable pageable) {
        if (status != null) {
            return fraudAlertRepository.findByStatusOrderByDetectedAtDesc(status, pageable)
                    .map(FraudDtos.FraudAlertDto::from);
        }
        return fraudAlertRepository.findAll(pageable).map(FraudDtos.FraudAlertDto::from);
    }

    @Transactional(readOnly = true)
    public List<FraudDtos.FraudAlertDto> forProduct(Long productId) {
        return fraudAlertRepository.findByProductIdOrderByDetectedAtDesc(productId)
                .stream()
                .map(FraudDtos.FraudAlertDto::from)
                .toList();
    }

    @Transactional
    public FraudDtos.FraudAlertDto updateStatus(Long alertId, FraudDtos.UpdateFraudAlertStatusRequest request) {
        FraudAlert alert = fraudAlertRepository.findById(alertId)
                .orElseThrow(() -> ResourceNotFoundException.of("Fraud alert", alertId));
        alert.setStatus(request.status());
        if (request.status() == AlertStatus.ACKNOWLEDGED && alert.getAcknowledgedAt() == null) {
            alert.setAcknowledgedAt(Instant.now());
        }
        if (request.status() == AlertStatus.RESOLVED || request.status() == AlertStatus.DISMISSED) {
            alert.setResolvedAt(Instant.now());
            alert.setResolvedBy(currentUserService.require().getEmail());
            alert.setResolutionNotes(request.notes());
        }
        fraudAlertRepository.save(alert);
        auditService.record("FRAUD_ALERT_" + request.status(), "FraudAlert", alertId,
                "Fraud alert " + alert.getType() + " marked " + request.status());
        return FraudDtos.FraudAlertDto.from(alert);
    }

    @Transactional(readOnly = true)
    public FraudDtos.RiskSummaryDto riskSummary() {
        List<FraudAlert> open = fraudAlertRepository.findByStatusOrderByDetectedAtDesc(AlertStatus.OPEN);
        double avg = open.stream().mapToInt(FraudAlert::getRiskScore).average().orElse(0);
        return new FraudDtos.RiskSummaryDto(
                fraudAlertRepository.countByStatus(AlertStatus.OPEN),
                fraudAlertRepository.countBySeverity(AlertSeverity.CRITICAL),
                fraudAlertRepository.countBySeverity(AlertSeverity.HIGH),
                fraudAlertRepository.countBySeverity(AlertSeverity.MEDIUM),
                fraudAlertRepository.countBySeverity(AlertSeverity.LOW),
                Math.round(avg * 100.0) / 100.0
        );
    }

    @Transactional(readOnly = true)
    public long countOpenAlertsForProduct(Long productId) {
        return fraudAlertRepository.countByProductIdAndStatus(productId, AlertStatus.OPEN);
    }

    @Transactional(readOnly = true)
    public Map<String, Long> alertTypeBreakdown() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (FraudAlert alert : fraudAlertRepository.findAll()) {
            counts.merge(alert.getType(), 1L, Long::sum);
        }
        return counts;
    }

    private FraudAlert buildAlert(Product product, Trigger trigger, int score, String fingerprint) {
        FraudAlert alert = new FraudAlert();
        alert.setFingerprint(fingerprint);
        alert.setType(trigger.type());
        alert.setProduct(product);
        alert.setRiskScore(score);
        alert.setReasons(trigger.reason());
        alert.setDetails("Rule='" + trigger.type() + "' weight=" + trigger.weight()
                + " product=" + product.getPublicId());
        AlertSeverity severity = score >= 80 ? AlertSeverity.CRITICAL
                : score >= 60 ? AlertSeverity.HIGH
                : score >= 35 ? AlertSeverity.MEDIUM
                : AlertSeverity.LOW;
        alert.setSeverity(severity);
        alert.setStatus(AlertStatus.OPEN);
        alert.setDetectedAt(Instant.now());
        return alert;
    }

    private String fingerprint(Product product, String type) {
        return LedgerHashing.sha256(type + ":" + product.getPublicId());
    }
}
