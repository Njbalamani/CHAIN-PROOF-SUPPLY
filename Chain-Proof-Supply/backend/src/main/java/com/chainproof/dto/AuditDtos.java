package com.chainproof.dto;

import com.chainproof.domain.AuditLog;
import java.time.Instant;

public final class AuditDtos {

    private AuditDtos() {
    }

    public record AuditLogDto(
            Long id,
            String actorEmail,
            Long actorId,
            Long organizationId,
            String action,
            String entityType,
            String entityId,
            String description,
            String ipAddress,
            String userAgent,
            String metadata,
            Instant occurredAt
    ) {
        public static AuditLogDto from(AuditLog a) {
            return new AuditLogDto(
                    a.getId(),
                    a.getActorEmail(),
                    a.getActorId(),
                    a.getOrganizationId(),
                    a.getAction(),
                    a.getEntityType(),
                    a.getEntityId(),
                    a.getDescription(),
                    a.getIpAddress(),
                    a.getUserAgent(),
                    a.getMetadata(),
                    a.getOccurredAt()
            );
        }
    }
}
