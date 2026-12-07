package com.chainproof.blockchain;

import com.chainproof.domain.BlockchainTransaction;
import com.chainproof.domain.enums.BlockchainStatus;
import com.chainproof.repository.BlockchainTransactionRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * A clearly-labelled simulated development ledger. Transactions are persisted in the
 * application database and linked with SHA-256 hashes so that tampering is detectable.
 * This is NOT a Hyperledger Fabric transaction and every record is marked
 * {@code simulated=true} and {@code status=SIMULATED}.
 */
@Component
@ConditionalOnProperty(name = "chainproof.blockchain.mode", havingValue = "simulated", matchIfMissing = true)
public class SimulatedLedgerAdapter implements LedgerAdapter {

    public static final String NETWORK = "SIMULATED-DEVELOPMENT-LEDGER";
    public static final String CHANNEL = "simulated-channel";

    private final BlockchainTransactionRepository transactionRepository;

    public SimulatedLedgerAdapter(BlockchainTransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    @Override
    public LedgerCommit commit(LedgerRequest request) {
        long blockNumber = request.tip().blockNumber() + 1;
        String previousHash = request.tip().previousHash() == null || request.tip().previousHash().isBlank()
                ? LedgerHashing.GENESIS_HASH
                : request.tip().previousHash();
        String txId = "SIM-" + blockNumber + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        String transactionHash = LedgerHashing.chainHash(
                previousHash, request.payloadHash(), txId, blockNumber);
        return new LedgerCommit(
                txId,
                BlockchainStatus.SIMULATED,
                true,
                previousHash,
                transactionHash,
                blockNumber,
                NETWORK,
                CHANNEL,
                Instant.now(),
                null
        );
    }

    @Override
    public LedgerVerifyResult verifyProduct(String productPublicId) {
        List<BlockchainTransaction> txs =
                transactionRepository.findByProductPublicIdOrderByBlockNumberAsc(productPublicId);
        boolean intact = !txs.isEmpty();
        for (BlockchainTransaction tx : txs) {
            if (!LedgerIntegrity.verifySingle(tx) || !hasValidPredecessor(tx)) {
                intact = false;
                break;
            }
        }
        String latest = txs.isEmpty()
                ? null
                : txs.get(txs.size() - 1).getTxId();
        return new LedgerVerifyResult(
                !txs.isEmpty(),
                intact,
                txs.size(),
                latest,
                true,
                NETWORK,
                intact
                        ? "Simulated ledger history is intact and hash-linked."
                        : "Simulated ledger history failed integrity checks."
        );
    }

    private boolean hasValidPredecessor(BlockchainTransaction tx) {
        String expectedPrev;
        if (tx.getBlockNumber() <= 1) {
            expectedPrev = LedgerHashing.GENESIS_HASH;
        } else {
            expectedPrev = transactionRepository
                    .findByBlockNumberAndSimulatedTrue(tx.getBlockNumber() - 1)
                    .map(BlockchainTransaction::getTransactionHash)
                    .orElse(null);
        }
        if (expectedPrev == null) {
            return false;
        }
        String actualPrev = tx.getPreviousHash() == null || tx.getPreviousHash().isBlank()
                ? LedgerHashing.GENESIS_HASH
                : tx.getPreviousHash();
        return expectedPrev.equals(actualPrev);
    }

    @Override
    public boolean simulated() {
        return true;
    }

    @Override
    public String mode() {
        return "simulated";
    }

    @Override
    public String network() {
        return NETWORK;
    }

    @Override
    public String channel() {
        return CHANNEL;
    }
}
