package com.chainproof.repository;

import com.chainproof.domain.PurchaseOrder;
import com.chainproof.domain.enums.PurchaseOrderStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {
    Optional<PurchaseOrder> findByPoNumberIgnoreCase(String poNumber);

    boolean existsByPoNumberIgnoreCase(String poNumber);

    List<PurchaseOrder> findBySupplierIdOrderByCreatedAtDesc(Long supplierId);

    List<PurchaseOrder> findByBuyerOrganizationIdOrderByCreatedAtDesc(Long buyerOrganizationId);

    long countByStatus(PurchaseOrderStatus status);
}
