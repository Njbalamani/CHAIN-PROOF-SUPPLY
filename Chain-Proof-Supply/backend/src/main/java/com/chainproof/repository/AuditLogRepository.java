package com.chainproof.repository;

import com.chainproof.domain.AuditLog;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    Page<AuditLog> findAllByOrderByOccurredAtDesc(Pageable pageable);

    @Query("""
            select a from AuditLog a
            where (lower(coalesce(a.actorEmail, '')) like lower(concat('%', :q, '%'))
                   or lower(a.action) like lower(concat('%', :q, '%'))
                   or lower(coalesce(a.entityType, '')) like lower(concat('%', :q, '%')))
              and a.occurredAt >= :from
              and a.occurredAt <= :to
            order by a.occurredAt desc
            """)
    Page<AuditLog> search(@Param("q") String q,
                          @Param("from") Instant from,
                          @Param("to") Instant to,
                          Pageable pageable);
}
