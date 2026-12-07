package com.chainproof.domain;

import com.chainproof.domain.enums.VerificationResult;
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
@Table(name = "verification_requests", indexes = {
        @Index(name = "idx_vr_qr", columnList = "qr_code"),
        @Index(name = "idx_vr_ip", columnList = "ip_address"),
        @Index(name = "idx_vr_time", columnList = "verified_at")
})
@Getter
@Setter
@NoArgsConstructor
public class VerificationRequest extends BaseEntity {

    @Column(name = "qr_code", nullable = false, length = 80)
    private String qrCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", nullable = false, length = 20)
    private VerificationResult result;

    @Column(name = "risk_score", nullable = false)
    private int riskScore;

    @Column(name = "reasons", length = 2000)
    private String reasons;

    @Column(name = "ip_address", length = 60)
    private String ipAddress;

    @Column(name = "user_agent", length = 400)
    private String userAgent;

    @Column(name = "country", length = 120)
    private String country;

    @Column(name = "verified_at", nullable = false)
    private Instant verifiedAt = Instant.now();
}
