package edu.campus.nms.service;

import edu.campus.nms.domain.AuditLog;
import edu.campus.nms.dto.AuditLogResponse;
import edu.campus.nms.repository.AuditLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Persists administrative and protocol operations to an immutable audit trail.
 */
@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void record(String action, String targetResource, String targetId, String outcome, String details) {
        recordAs(resolveCurrentUsername(), action, targetResource, targetId, outcome, details);
    }

    @Transactional
    public void recordAs(
            String actorUsername,
            String action,
            String targetResource,
            String targetId,
            String outcome,
            String details
    ) {
        AuditLog log = new AuditLog();
        log.setActorUsername(actorUsername != null ? actorUsername : "SYSTEM");
        log.setAction(action);
        log.setTargetResource(targetResource);
        log.setTargetId(targetId);
        log.setOutcome(outcome);
        log.setDetails(details);
        log.setSourceIp(resolveClientIp());
        auditLogRepository.save(log);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> listLogs(String actorUsername, Pageable pageable) {
        Page<AuditLog> page = (actorUsername != null && !actorUsername.isBlank())
                ? auditLogRepository.findByActorUsernameOrderByCreatedAtDesc(actorUsername.trim(), pageable)
                : auditLogRepository.findAllByOrderByCreatedAtDesc(pageable);
        return page.map(this::toResponse);
    }

    private AuditLogResponse toResponse(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getActorUsername(),
                log.getAction(),
                log.getTargetResource(),
                log.getTargetId(),
                log.getOutcome(),
                log.getDetails(),
                log.getSourceIp(),
                log.getCreatedAt()
        );
    }

    private String resolveCurrentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return "SYSTEM";
    }

    private String resolveClientIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest req = attrs.getRequest();
            String forwarded = req.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                return forwarded.split(",")[0].trim();
            }
            return req.getRemoteAddr();
        }
        return null;
    }
}
