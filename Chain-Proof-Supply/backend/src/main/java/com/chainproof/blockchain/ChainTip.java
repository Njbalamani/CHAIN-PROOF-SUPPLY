package com.chainproof.blockchain;

public record ChainTip(String previousHash, long blockNumber) {

    public static ChainTip genesis() {
        return new ChainTip(LedgerHashing.GENESIS_HASH, 0L);
    }
}
