package com.chainproof.blockchain;

import com.chainproof.domain.BlockchainTransaction;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Re-computes and validates the simulated hash chain from persisted data.
 */
public final class LedgerIntegrity {

    private LedgerIntegrity() {
    }

    public record Result(boolean intact, long checked, List<String> issues) {
    }

    public static Result checkChain(List<BlockchainTransaction> transactions) {
        List<String> issues = new ArrayList<>();
        List<BlockchainTransaction> simulated = transactions.stream()
                .filter(BlockchainTransaction::isSimulated)
                .sorted(Comparator.comparingLong(BlockchainTransaction::getBlockNumber))
                .toList();

        String expectedPrev = LedgerHashing.GENESIS_HASH;
        long checked = 0;
        for (BlockchainTransaction tx : simulated) {
            checked++;
            if (!verifySingle(tx)) {
                issues.add("Stored hash mismatch for transaction " + tx.getTxId());
            }
            String prev = tx.getPreviousHash() == null || tx.getPreviousHash().isBlank()
                    ? LedgerHashing.GENESIS_HASH
                    : tx.getPreviousHash();
            if (!expectedPrev.equals(prev)) {
                issues.add("Broken chain link at block " + tx.getBlockNumber()
                        + ": expected previous " + expectedPrev + " but found " + prev);
            }
            expectedPrev = tx.getTransactionHash();
        }
        return new Result(issues.isEmpty(), checked, issues);
    }

    public static boolean verifySingle(BlockchainTransaction tx) {
        String payload = tx.getPayload() == null ? "" : tx.getPayload();
        String recomputedPayloadHash = LedgerHashing.sha256(payload);
        if (!recomputedPayloadHash.equals(tx.getPayloadHash())) {
            return false;
        }
        if (tx.isSimulated()) {
            String recomputed = LedgerHashing.chainHash(
                    tx.getPreviousHash(), tx.getPayloadHash(), tx.getTxId(), tx.getBlockNumber());
            return recomputed.equals(tx.getTransactionHash());
        }
        return true;
    }
}
