package com.chainproof.repository;

import com.chainproof.domain.Shipment;
import com.chainproof.domain.enums.ShipmentStatus;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShipmentRepository extends JpaRepository<Shipment, Long> {

    Optional<Shipment> findByTrackingNumber(String trackingNumber);

    boolean existsByTrackingNumber(String trackingNumber);

    long countByStatus(ShipmentStatus status);

    List<Shipment> findByProductId(Long productId);

    List<Shipment> findByExpectedDeliveryDateBeforeAndStatusIn(LocalDate date, Collection<ShipmentStatus> statuses);

    @Query("""
            select s from Shipment s
            where (:status is null or s.status = :status)
              and (:q is null or lower(s.trackingNumber) like lower(concat('%', :q, '%'))
                   or lower(coalesce(s.carrierName, '')) like lower(concat('%', :q, '%')))
            """)
    Page<Shipment> search(@Param("status") ShipmentStatus status, @Param("q") String q, Pageable pageable);

    @Query("select s.status, count(s) from Shipment s group by s.status")
    List<Object[]> countGroupedByStatus();
}
