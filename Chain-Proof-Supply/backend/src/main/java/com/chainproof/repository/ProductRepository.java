package com.chainproof.repository;

import com.chainproof.domain.Product;
import com.chainproof.domain.enums.ProductStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findByPublicId(String publicId);

    Optional<Product> findBySkuIgnoreCase(String sku);

    boolean existsBySkuIgnoreCase(String sku);

    long countByStatus(ProductStatus status);

    long countByManufacturerId(Long manufacturerId);

    long countByCurrentCustodianId(Long custodianId);

    @Query("""
            select p from Product p
            where (:status is null or p.status = :status)
              and (:manufacturerId is null or p.manufacturer.id = :manufacturerId)
              and (:custodianId is null or p.currentCustodian.id = :custodianId)
              and (:q is null or lower(p.name) like lower(concat('%', :q, '%'))
                   or lower(p.sku) like lower(concat('%', :q, '%')))
            """)
    Page<Product> search(@Param("status") ProductStatus status,
                         @Param("manufacturerId") Long manufacturerId,
                         @Param("custodianId") Long custodianId,
                         @Param("q") String q,
                         Pageable pageable);

    @Query("select p.status, count(p) from Product p group by p.status")
    List<Object[]> countGroupedByStatus();
}
