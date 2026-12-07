package com.chainproof.domain;

import com.chainproof.domain.enums.AlertSeverity;
import com.chainproof.domain.enums.AlertStatus;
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
@Table(name = "fraud_alerts", indexes = {
        @Index(name = "idx_fa_status", columnList = "status"),
        @Index(name = "idx_fa_severity", columnList = "severity"),
        @Index(name = "idx_fa_product", columnList = "product_id")
})
@Getter
@Setter
@NoArgsConstructor
public class FraudAlert extends BaseEntity {

    @Column(name = "fingerprint", nullable = false, unique = true, length = 160)
    private String fingerprint;

    @Column(name = "type", nullable = false, length = 60)
    private String type;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 20)
    private AlertSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AlertStatus status = AlertStatus.OPEN;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(name = "risk_score", nullable = false)
    private int riskScore;

    @Column(name = "reasons", nullable = false, length = 2000)
    private String reasons;

    @Column(name = "details", columnDefinition = "text")
    private String details;

    @Column(name = "detected_at", nullable = false)
    private Instant detectedAt = Instant.now();

    @Column(name = "acknowledged_at")
    private Instant acknowledgedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "resolved_by", length = 200)
    private String resolvedBy;

    @Column(name = "resolution_notes", length = 1500)
    private String resolutionNotes;
}
