package com.chainproof.repository;

import com.chainproof.domain.OrganizationVerification;
import com.chainproof.domain.enums.OrgStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizationVerificationRepository extends JpaRepository<OrganizationVerification, Long> {

    List<OrganizationVerification> findByOrganizationIdOrderBySubmittedAtDesc(Long organizationId);

    List<OrganizationVerification> findByStatusOrderBySubmittedAtDesc(OrgStatus status);

    Optional<OrganizationVerification> findFirstByOrganizationIdOrderBySubmittedAtDesc(Long organizationId);

    long countByStatus(OrgStatus status);
}
