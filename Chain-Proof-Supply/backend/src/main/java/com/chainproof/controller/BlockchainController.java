package com.chainproof.controller;

import com.chainproof.blockchain.BlockchainService;
import com.chainproof.common.PageResponse;
import com.chainproof.domain.enums.BlockchainStatus;
import com.chainproof.domain.enums.BlockchainTxType;
import com.chainproof.dto.BlockchainDtos;
import com.chainproof.repository.BlockchainTransactionRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/blockchain")
@Tag(name = "Blockchain Ledger")
public class BlockchainController {

    private final BlockchainService blockchainService;
    private final BlockchainTransactionRepository transactionRepository;

    public BlockchainController(BlockchainService blockchainService,
                                BlockchainTransactionRepository transactionRepository) {
        this.blockchainService = blockchainService;
        this.transactionRepository = transactionRepository;
    }

    @GetMapping("/transactions")
    @Operation(summary = "List blockchain transactions")
    public PageResponse<BlockchainDtos.BlockchainTransactionDto> transactions(
            @RequestParam(required = false) BlockchainStatus status,
            @RequestParam(required = false) BlockchainTxType type,
            @RequestParam(required = false) String productId,
            @PageableDefault(size = 20, sort = "blockNumber", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return PageResponse.from(
                transactionRepository.search(status, type, productId, pageable),
                BlockchainDtos.BlockchainTransactionDto::from);
    }

    @GetMapping("/transactions/{txId}")
    @Operation(summary = "Get a blockchain transaction")
    public BlockchainDtos.BlockchainTransactionDto transaction(@PathVariable String txId) {
        return blockchainService.getTransaction(txId);
    }

    @GetMapping("/transactions/{txId}/verify")
    @Operation(summary = "Verify a blockchain transaction hash")
    public BlockchainDtos.TxVerificationDto verify(@PathVariable String txId) {
        return blockchainService.verifyTransaction(txId);
    }

    @GetMapping("/products/{publicId}/history")
    @Operation(summary = "Get the ledger history for a product")
    public List<BlockchainDtos.BlockchainTransactionDto> productHistory(@PathVariable String publicId) {
        return blockchainService.getProductHistory(publicId);
    }

    @GetMapping("/info")
    @Operation(summary = "Get ledger mode and transaction counters")
    public BlockchainDtos.LedgerInfoDto info() {
        return blockchainService.info();
    }

    @GetMapping("/integrity")
    @Operation(summary = "Verify the integrity of the hash-chained transaction history")
    public BlockchainDtos.ChainIntegrityDto integrity() {
        return blockchainService.verifyChainIntegrity();
    }
}
