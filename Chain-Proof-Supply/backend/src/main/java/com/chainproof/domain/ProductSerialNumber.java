package com.chainproof.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "product_serial_numbers",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_serial_serial", columnNames = "serial_number")
        },
        indexes = {
                @Index(name = "idx_serial_product", columnList = "product_id"),
                @Index(name = "idx_serial_batch", columnList = "batch_id")
        })
@Getter
@Setter
@NoArgsConstructor
public class ProductSerialNumber extends BaseEntity {

    @Column(name = "serial_number", nullable = false, unique = true, length = 100)
    private String serialNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "batch_id")
    private ProductBatch batch;

    @Column(name = "status", nullable = false, length = 30)
    private String status = "ACTIVE";

    @Column(name = "assigned_at", nullable = false)
    private Instant assignedAt = Instant.now();
}
