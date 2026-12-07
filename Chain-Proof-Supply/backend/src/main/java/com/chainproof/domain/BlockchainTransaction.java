package com.chainproof.domain;

import com.chainproof.domain.enums.BlockchainStatus;
import com.chainproof.domain.enums.BlockchainTxType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "blockchain_transactions", indexes = {
        @Index(name = "idx_bt_status", columnList = "status"),
        @Index(name = "idx_bt_product", columnList = "product_public_id"),
        @Index(name = "idx_bt_type", columnList = "tx_type")
})
@Getter
@Setter
@NoArgsConstructor
public class BlockchainTransaction extends BaseEntity {

    @Column(name = "tx_id", nullable = false, unique = true, length = 120)
    private String txId;

    @Enumerated(EnumType.STRING)
    @Column(name = "tx_type", nullable = false, length = 40)
    private BlockchainTxType txType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BlockchainStatus status = BlockchainStatus.PENDING;

    @Column(name = "product_public_id", length = 36)
    private String productPublicId;

    @Column(name = "batch_code", length = 100)
    private String batchCode;

    @Column(name = "payload", columnDefinition = "text")
    private String payload;

    @Column(name = "payload_hash", nullable = false, length = 64)
    private String payloadHash;

    @Column(name = "previous_hash", length = 64)
    private String previousHash;

    @Column(name = "transaction_hash", nullable = false, length = 64)
    private String transactionHash;

    @Column(name = "block_number", nullable = false)
    private long blockNumber;

    @Column(name = "network", nullable = false, length = 60)
    private String network;

    @Column(name = "channel_name", length = 80)
    private String channelName;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt = Instant.now();

    @Column(name = "committed_at")
    private Instant committedAt;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "is_simulated", nullable = false)
    private boolean simulated = true;
}
