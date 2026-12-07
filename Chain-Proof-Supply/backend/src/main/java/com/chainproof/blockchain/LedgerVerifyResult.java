package com.chainproof.blockchain;

public record LedgerVerifyResult(
        boolean productExistsOnLedger,
        boolean historyIntact,
        long transactionCount,
        String latestTransactionId,
        boolean simulated,
        String network,
        String message
) {
}
