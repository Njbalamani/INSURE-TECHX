package com.insuretechx.audit;

import com.insuretechx.audit.entity.AuditLog;
import com.insuretechx.audit.repository.AuditLogRepository;
import com.insuretechx.security.SecurityUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Arrays;
import java.util.stream.Collectors;

@Aspect
@Component
public class AuditAspect {

    private static final Logger log = LoggerFactory.getLogger(AuditAspect.class);
    private final AuditLogRepository repository;

    public AuditAspect(AuditLogRepository repository) { this.repository = repository; }

    @Around("@annotation(audited)")
    public Object audit(ProceedingJoinPoint joinPoint, Audited audited) throws Throwable {
        Object result = joinPoint.proceed();
        try {
            AuditLog entry = new AuditLog();
            entry.setActor(SecurityUtils.currentUsername() == null ? "system" : SecurityUtils.currentUsername());
            entry.setAction(audited.action());
            entry.setEntityType(audited.entityType().isEmpty()
                    ? joinPoint.getTarget().getClass().getSimpleName() : audited.entityType());
            String args = Arrays.stream(joinPoint.getArgs())
                    .map(a -> a == null ? "null" : String.valueOf(a))
                    .map(s -> s.length() > 500 ? s.substring(0, 500) : s)
                    .collect(Collectors.joining(", "));
            entry.setDetails(args);
            entry.setOccurredAt(Instant.now());
            if (result != null && result.getClass().getName().contains("Dto")) {
                String id = String.valueOf(result);
                entry.setEntityId(id.length() > 60 ? id.substring(0, 60) : id);
            }
            repository.save(entry);
        } catch (Exception ex) {
            log.warn("Audit write failed: {}", ex.getMessage());
        }
        return result;
    }
}
