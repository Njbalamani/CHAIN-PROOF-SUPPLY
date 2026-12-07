package com.chainproof.repository;

import com.chainproof.domain.RawMaterial;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RawMaterialRepository extends JpaRepository<RawMaterial, Long> {
    Optional<RawMaterial> findByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCase(String code);

    List<RawMaterial> findBySupplierId(Long supplierId);
}
