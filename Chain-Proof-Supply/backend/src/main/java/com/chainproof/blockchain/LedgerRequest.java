package com.chainproof.blockchain;

import com.chainproof.domain.enums.BlockchainTxType;

public record LedgerRequest(
        BlockchainTxType txType,
        String productPublicId,
        String batchCode,
        String payloadJson,
        String payloadHash,
        ChainTip tip
) {
}
