package com.chainproof.blockchain;

import com.chainproof.common.exception.ResourceNotFoundException;
import com.chainproof.domain.BlockchainTransaction;
import com.chainproof.domain.enums.BlockchainStatus;
import com.chainproof.domain.enums.BlockchainTxType;
import com.chainproof.dto.BlockchainDtos;
import com.chainproof.repository.BlockchainTransactionRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Facade over the active {@link LedgerAdapter}. It builds the payload, computes its
 * hash, commits through the adapter, and persists the resulting transaction for the
 * transaction explorer. Simulated and real Fabric transactions are clearly distinguished
 * by {@code simulated} and {@code status}.
 */
@Service
public class BlockchainService {

    private final LedgerAdapter adapter;
    private final BlockchainTransactionRepository transactionRepository;
    private final ObjectMapper objectMapper;
    private final Object ledgerLock = new Object();

    public BlockchainService(LedgerAdapter adapter,
                             BlockchainTransactionRepository transactionRepository,
                             ObjectMapper objectMapper) {
        this.adapter = adapter;
        this.transactionRepository = transactionRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public BlockchainTransaction record(BlockchainTxType type,
                                        String productPublicId,
                                        String batchCode,
                                        Map<String, Object> payload) {
        String payloadJson = serialize(payload);
        String payloadHash = LedgerHashing.sha256(payloadJson);

        synchronized (ledgerLock) {
            ChainTip tip = adapter.simulated()
                    ? transactionRepository.findTopByOrderByBlockNumberDesc()
                        .map(tx -> new ChainTip(tx.getTransactionHash(), tx.getBlockNumber()))
                        .orElse(ChainTip.genesis())
                    : ChainTip.genesis();

            LedgerCommit commit = adapter.commit(new LedgerRequest(
                    type, productPublicId, batchCode, payloadJson, payloadHash, tip));

            BlockchainTransaction tx = new BlockchainTransaction();
            tx.setTxId(commit.txId());
            tx.setTxType(type);
            tx.setStatus(commit.status());
            tx.setProductPublicId(productPublicId);
            tx.setBatchCode(batchCode);
            tx.setPayload(payloadJson);
            tx.setPayloadHash(payloadHash);
            tx.setPreviousHash(commit.previousHash());
            tx.setTransactionHash(commit.transactionHash());
            tx.setBlockNumber(commit.blockNumber());
            tx.setNetwork(commit.network());
            tx.setChannelName(commit.channel());
            tx.setSubmittedAt(Instant.now());
            tx.setCommittedAt(commit.committedAt());
            tx.setSimulated(commit.simulated());
            tx.setErrorMessage(commit.error());
            return transactionRepository.saveAndFlush(tx);
        }
    }

    @Transactional(readOnly = true)
    public List<BlockchainDtos.BlockchainTransactionDto> getProductHistory(String productPublicId) {
        return transactionRepository.findByProductPublicIdOrderByBlockNumberAsc(productPublicId)
                .stream()
                .map(BlockchainDtos.BlockchainTransactionDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public BlockchainDtos.BlockchainTransactionDto getTransaction(String txId) {
        return transactionRepository.findByTxId(txId)
                .map(BlockchainDtos.BlockchainTransactionDto::from)
                .orElseThrow(() -> ResourceNotFoundException.of("Blockchain transaction", txId));
    }

    @Transactional(readOnly = true)
    public BlockchainDtos.TxVerificationDto verifyTransaction(String txId) {
        BlockchainTransaction tx = transactionRepository.findByTxId(txId)
                .orElseThrow(() -> ResourceNotFoundException.of("Blockchain transaction", txId));

        List<String> issues = new ArrayList<>();
        boolean hashValid = LedgerIntegrity.verifySingle(tx);
        if (!hashValid) {
            issues.add("Stored payload/transaction hash does not match the recomputed hash");
        }
        String expectedHash = tx.isSimulated()
                ? LedgerHashing.chainHash(tx.getPreviousHash(), tx.getPayloadHash(),
                    tx.getTxId(), tx.getBlockNumber())
                : tx.getTransactionHash();

        if (tx.isSimulated() && tx.getBlockNumber() > 1) {
            BlockchainTransaction previous = transactionRepository
                    .findByBlockNumberAndSimulatedTrue(tx.getBlockNumber() - 1)
                    .orElse(null);
            if (previous == null) {
                issues.add("Previous block is missing; chain linkage cannot be verified");
            } else if (!previous.getTransactionHash().equals(tx.getPreviousHash())) {
                issues.add("Previous hash does not match the preceding transaction");
            }
        }
        if (!tx.isSimulated() && tx.getStatus() != BlockchainStatus.CONFIRMED) {
            issues.add("Fabric transaction is not confirmed");
        }

        boolean valid = issues.isEmpty();
        String message = valid
                ? (tx.isSimulated()
                    ? "Simulated transaction hash and chain link are valid."
                    : "Fabric transaction is confirmed on the network.")
                : String.join("; ", issues);
        return new BlockchainDtos.TxVerificationDto(
                tx.getTxId(),
                valid,
                tx.isSimulated(),
                tx.getStatus().name(),
                message,
                tx.getTransactionHash(),
                expectedHash,
                tx.getBlockNumber(),
                tx.getNetwork()
        );
    }

    @Transactional(readOnly = true)
    public BlockchainDtos.ChainIntegrityDto verifyChainIntegrity() {
        List<BlockchainTransaction> all = transactionRepository.findAllByOrderByBlockNumberDesc();
        if (adapter.simulated()) {
            LedgerIntegrity.Result result = LedgerIntegrity.checkChain(all);
            return new BlockchainDtos.ChainIntegrityDto(
                    adapter.mode(), true, result.checked(), result.intact(), result.issues());
        }
        List<String> issues = new ArrayList<>();
        long checked = 0;
        for (BlockchainTransaction tx : all) {
            if (!tx.isSimulated()) {
                checked++;
                if (tx.getStatus() != BlockchainStatus.CONFIRMED) {
                    issues.add("Unconfirmed Fabric transaction " + tx.getTxId());
                }
                if (!LedgerIntegrity.verifySingle(tx)) {
                    issues.add("Payload hash mismatch for " + tx.getTxId());
                }
            }
        }
        return new BlockchainDtos.ChainIntegrityDto(
                adapter.mode(), false, checked, issues.isEmpty(), issues);
    }

    @Transactional(readOnly = true)
    public BlockchainDtos.LedgerInfoDto info() {
        long total = transactionRepository.count();
        long confirmed = transactionRepository.countByStatus(BlockchainStatus.CONFIRMED);
        long simulated = transactionRepository.countBySimulated(true);
        long failed = transactionRepository.countByStatus(BlockchainStatus.FAILED);
        Long latestBlock = transactionRepository.findTopByOrderByBlockNumberDesc()
                .map(BlockchainTransaction::getBlockNumber)
                .orElse(0L);
        return new BlockchainDtos.LedgerInfoDto(
                adapter.mode(),
                adapter.simulated(),
                adapter.network(),
                adapter.channel(),
                total,
                confirmed,
                simulated,
                failed,
                latestBlock
        );
    }

    @Transactional(readOnly = true)
    public LedgerVerifyResult verifyProduct(String productPublicId) {
        return adapter.verifyProduct(productPublicId);
    }

    public boolean simulated() {
        return adapter.simulated();
    }

    public String mode() {
        return adapter.mode();
    }

    public String network() {
        return adapter.network();
    }

    private String serialize(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new LedgerException("Unable to serialize ledger payload", ex);
        }
    }
}
