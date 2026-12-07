package com.chainproof.repository;

import com.chainproof.domain.SupplyChainEvent;
import com.chainproof.domain.enums.LifecycleStage;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SupplyChainEventRepository extends JpaRepository<SupplyChainEvent, Long> {

    List<SupplyChainEvent> findByProductIdOrderBySequenceNumberAsc(Long productId);

    Optional<SupplyChainEvent> findTopByProductIdOrderBySequenceNumberDesc(Long productId);

    long countByProductId(Long productId);

    boolean existsByProductIdAndStage(Long productId, LifecycleStage stage);

    List<SupplyChainEvent> findAllByOrderByEventTimestampDesc();

    List<SupplyChainEvent> findByResponsibleOrgIdOrderByEventTimestampDesc(Long organizationId);

    List<SupplyChainEvent> findByEventTimestampAfter(Instant after);

    @Query("select e.stage, count(e) from SupplyChainEvent e group by e.stage")
    List<Object[]> countGroupedByStage();
}
