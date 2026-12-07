package com.chainproof.repository;

import com.chainproof.domain.CustodyTransfer;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustodyTransferRepository extends JpaRepository<CustodyTransfer, Long> {

    List<CustodyTransfer> findByProductIdOrderByTransferredAtDesc(Long productId);

    Optional<CustodyTransfer> findTopByProductIdOrderByTransferredAtDesc(Long productId);
}
