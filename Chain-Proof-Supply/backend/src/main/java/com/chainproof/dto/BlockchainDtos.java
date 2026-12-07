package com.chainproof.dto;

import com.chainproof.domain.BlockchainTransaction;
import java.time.Instant;
import java.util.List;

public final class BlockchainDtos {

    private BlockchainDtos() {
    }

    public record BlockchainTransactionDto(
            Long id,
            String txId,
            String txType,
            String status,
            String productPublicId,
            String batchCode,
            String payload,
            String payloadHash,
            String previousHash,
            String transactionHash,
            long blockNumber,
            String network,
            String channelName,
            boolean simulated,
            Instant submittedAt,
            Instant committedAt,
            String errorMessage
    ) {
        public static BlockchainTransactionDto from(BlockchainTransaction t) {
            return new BlockchainTransactionDto(
                    t.getId(),
                    t.getTxId(),
                    t.getTxType().name(),
                    t.getStatus().name(),
                    t.getProductPublicId(),
                    t.getBatchCode(),
                    t.getPayload(),
                    t.getPayloadHash(),
                    t.getPreviousHash(),
                    t.getTransactionHash(),
                    t.getBlockNumber(),
                    t.getNetwork(),
                    t.getChannelName(),
                    t.isSimulated(),
                    t.getSubmittedAt(),
                    t.getCommittedAt(),
                    t.getErrorMessage()
            );
        }
    }

    public record TxVerificationDto(
            String txId,
            boolean valid,
            boolean simulated,
            String status,
            String message,
            String transactionHash,
            String expectedHash,
            long blockNumber,
            String network
    ) {
    }

    public record LedgerInfoDto(
            String mode,
            boolean simulated,
            String network,
            String channel,
            long transactionCount,
            long confirmedCount,
            long simulatedCount,
            long failedCount,
            Long latestBlock
    ) {
    }

    public record ChainIntegrityDto(
            String mode,
            boolean simulated,
            long checkedTransactions,
            boolean intact,
            List<String> issues
    ) {
    }
}
