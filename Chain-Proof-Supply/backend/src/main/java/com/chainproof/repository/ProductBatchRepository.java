package com.chainproof.repository;

import com.chainproof.domain.ProductBatch;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductBatchRepository extends JpaRepository<ProductBatch, Long> {
    Optional<ProductBatch> findByBatchCode(String batchCode);

    boolean existsByBatchCode(String batchCode);

    List<ProductBatch> findByProductIdOrderByCreatedAtDesc(Long productId);
}
