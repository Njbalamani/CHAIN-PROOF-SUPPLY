package com.chainproof.repository;

import com.chainproof.domain.BlockchainTransaction;
import com.chainproof.domain.enums.BlockchainStatus;
import com.chainproof.domain.enums.BlockchainTxType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BlockchainTransactionRepository extends JpaRepository<BlockchainTransaction, Long> {

    Optional<BlockchainTransaction> findByTxId(String txId);

    Optional<BlockchainTransaction> findTopByOrderByBlockNumberDesc();

    Optional<BlockchainTransaction> findByBlockNumberAndSimulatedTrue(long blockNumber);

    List<BlockchainTransaction> findAllByOrderByBlockNumberDesc();

    List<BlockchainTransaction> findByProductPublicIdOrderByBlockNumberAsc(String productPublicId);

    long countByStatus(BlockchainStatus status);

    long countByTxType(BlockchainTxType txType);

    long countBySimulated(boolean simulated);

    @Query("""
            select t from BlockchainTransaction t
            where (:status is null or t.status = :status)
              and (:type is null or t.txType = :type)
              and (:productId is null or t.productPublicId = :productId)
            """)
    Page<BlockchainTransaction> search(@Param("status") BlockchainStatus status,
                                       @Param("type") BlockchainTxType type,
                                       @Param("productId") String productId,
                                       Pageable pageable);

    @Query("select t.txType, count(t) from BlockchainTransaction t group by t.txType")
    List<Object[]> countGroupedByType();
}
