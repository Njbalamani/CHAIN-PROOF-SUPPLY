package com.chainproof.repository;

import com.chainproof.domain.FraudAlert;
import com.chainproof.domain.enums.AlertSeverity;
import com.chainproof.domain.enums.AlertStatus;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FraudAlertRepository extends JpaRepository<FraudAlert, Long> {

    boolean existsByFingerprint(String fingerprint);

    long countByStatus(AlertStatus status);

    long countBySeverity(AlertSeverity severity);

    long countByProductIdAndStatus(Long productId, AlertStatus status);

    List<FraudAlert> findByProductIdOrderByDetectedAtDesc(Long productId);

    List<FraudAlert> findByStatusOrderByDetectedAtDesc(AlertStatus status);

    Page<FraudAlert> findByStatusOrderByDetectedAtDesc(AlertStatus status, Pageable pageable);

    @Query("""
            select count(distinct a.product.id) from FraudAlert a
            where a.status = :status and a.product is not null
            """)
    long countDistinctProductsByStatus(@Param("status") AlertStatus status);
}
