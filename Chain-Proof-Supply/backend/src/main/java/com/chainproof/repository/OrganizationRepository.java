package com.chainproof.repository;

import com.chainproof.domain.Organization;
import com.chainproof.domain.enums.OrgStatus;
import com.chainproof.domain.enums.OrgType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {

    Optional<Organization> findByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCase(String name);

    long countByStatus(OrgStatus status);

    long countByType(OrgType type);

    @Query("""
            select o from Organization o
            where (:status is null or o.status = :status)
              and (:type is null or o.type = :type)
              and (:q is null or lower(o.name) like lower(concat('%', :q, '%')))
            """)
    Page<Organization> search(@Param("status") OrgStatus status,
                              @Param("type") OrgType type,
                              @Param("q") String q,
                              Pageable pageable);
}
