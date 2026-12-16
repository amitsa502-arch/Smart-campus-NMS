package edu.campus.nms.dto;

import java.time.Instant;

public record AuditLogResponse(
        Long id,
        String actorUsername,
        String action,
        String targetResource,
        String targetId,
        String outcome,
        String details,
        String sourceIp,
        Instant createdAt
) {
}
