package com.chainproof.repository;

import com.chainproof.domain.VerificationRequest;
import com.chainproof.domain.enums.VerificationResult;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VerificationRequestRepository extends JpaRepository<VerificationRequest, Long> {

    long countByProductId(Long productId);

    long countByProductIdAndVerifiedAtAfter(Long productId, Instant after);

    @Query("""
            select count(distinct v.ipAddress) from VerificationRequest v
            where v.product.id = :productId and v.verifiedAt >= :after
            """)
    long countDistinctIpsSince(@Param("productId") Long productId, @Param("after") Instant after);

    long countByIpAddressAndVerifiedAtAfter(String ipAddress, Instant after);

    long countByVerifiedAtAfter(Instant after);

    long countByResult(VerificationResult result);

    List<VerificationRequest> findByQrCodeOrderByVerifiedAtDesc(String qrCode);

    Page<VerificationRequest> findAllByOrderByVerifiedAtDesc(Pageable pageable);
}
