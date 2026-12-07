package com.chainproof.service;

import com.chainproof.domain.AuditLog;
import com.chainproof.dto.AuditDtos;
import com.chainproof.repository.AuditLogRepository;
import com.chainproof.security.CurrentUserService;
import com.chainproof.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditLogRepository auditLogRepository;
    private final CurrentUserService currentUserService;

    public AuditService(AuditLogRepository auditLogRepository,
                        CurrentUserService currentUserService) {
        this.auditLogRepository = auditLogRepository;
        this.currentUserService = currentUserService;
    }

    public void record(String action, String entityType, Object entityId, String description) {
        record(action, entityType, entityId, description, null);
    }

    public void record(String action, String entityType, Object entityId,
                       String description, String metadata) {
        try {
            AuditLog entry = new AuditLog();
            entry.setAction(action);
            entry.setEntityType(entityType);
            entry.setEntityId(entityId != null ? entityId.toString() : null);
            entry.setDescription(description);
            entry.setMetadata(metadata);
            entry.setOccurredAt(Instant.now());
            currentUserService.optional().ifPresent(principal -> populateActor(entry, principal));
            HttpServletRequest request = currentRequest();
            if (request != null) {
                entry.setIpAddress(clientIp(request));
                String userAgent = request.getHeader("User-Agent");
                entry.setUserAgent(userAgent != null && userAgent.length() > 400
                        ? userAgent.substring(0, 400) : userAgent);
            }
            auditLogRepository.save(entry);
        } catch (Exception ex) {
            log.warn("Failed to write audit log for action {}: {}", action, ex.getMessage());
        }
    }

    private void populateActor(AuditLog entry, UserPrincipal principal) {
        entry.setActorEmail(principal.getEmail());
        entry.setActorId(principal.getId());
        entry.setOrganizationId(principal.getOrganizationId());
    }

    @Transactional(readOnly = true)
    public Page<AuditDtos.AuditLogDto> search(String query, Instant from, Instant to, Pageable pageable) {
        String q = (query == null || query.isBlank()) ? "" : query.trim();
        Instant start = from != null ? from : Instant.EPOCH;
        Instant end = to != null ? to : Instant.parse("9999-12-31T23:59:59Z");
        return auditLogRepository.search(q, start, end, pageable)
                .map(AuditDtos.AuditLogDto::from);
    }

    private HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return attrs.getRequest();
        }
        return null;
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
