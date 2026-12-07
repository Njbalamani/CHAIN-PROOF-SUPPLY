package com.chainproof.repository;

import com.chainproof.domain.Supplier;
import com.chainproof.domain.enums.SupplierStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {

    Optional<Supplier> findByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCase(String name);

    long countByStatus(SupplierStatus status);

    @Query("""
            select s from Supplier s
            where (:status is null or s.status = :status)
              and (:q is null or lower(s.name) like lower(concat('%', :q, '%')))
            """)
    Page<Supplier> search(@Param("status") SupplierStatus status, @Param("q") String q, Pageable pageable);
}
