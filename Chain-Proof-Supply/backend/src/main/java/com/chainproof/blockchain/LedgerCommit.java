package com.chainproof.blockchain;

import com.chainproof.domain.enums.BlockchainStatus;
import java.time.Instant;

public record LedgerCommit(
        String txId,
        BlockchainStatus status,
        boolean simulated,
        String previousHash,
        String transactionHash,
        long blockNumber,
        String network,
        String channel,
        Instant committedAt,
        String error
) {
}
