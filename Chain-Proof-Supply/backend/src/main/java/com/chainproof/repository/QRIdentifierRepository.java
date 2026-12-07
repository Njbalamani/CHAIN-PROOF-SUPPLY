package com.chainproof.repository;

import com.chainproof.domain.QRIdentifier;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QRIdentifierRepository extends JpaRepository<QRIdentifier, Long> {
    Optional<QRIdentifier> findByCode(String code);

    boolean existsByCode(String code);

    List<QRIdentifier> findByProductIdOrderByCreatedAtDesc(Long productId);
}
