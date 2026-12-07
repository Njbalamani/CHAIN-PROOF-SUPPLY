package com.chainproof.repository;

import com.chainproof.domain.ProductSerialNumber;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProductSerialNumberRepository extends JpaRepository<ProductSerialNumber, Long> {
    boolean existsBySerialNumber(String serialNumber);

    Optional<ProductSerialNumber> findBySerialNumber(String serialNumber);

    List<ProductSerialNumber> findByProductIdOrderByAssignedAtAsc(Long productId);

    long countByProductId(Long productId);

    @Query("""
            select s.serialNumber from ProductSerialNumber s
            group by s.serialNumber having count(s) > 1
            """)
    List<String> findDuplicateSerialNumbers();
}
