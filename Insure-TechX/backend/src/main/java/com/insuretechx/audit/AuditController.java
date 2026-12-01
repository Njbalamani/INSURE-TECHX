package com.insuretechx.audit;

import com.insuretechx.common.ApiResponse;
import com.insuretechx.common.PageResponse;
import com.insuretechx.audit.entity.AuditLog;
import com.insuretechx.audit.repository.AuditLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Map;

@RestController
@RequestMapping("/api/audit")
@CrossOrigin
public class AuditController {

    private final AuditLogRepository repository;

    public AuditController(AuditLogRepository repository) { this.repository = repository; }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','AUDITOR')")
    public ApiResponse<PageResponse<AuditLog>> search(
            @RequestParam(required = false) String actor,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @PageableDefault(size = 30, sort = "occurredAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Page<AuditLog> page = repository.search(actor, action, parse(from), parse(to), pageable);
        return ApiResponse.ok(PageResponse.from(page, log -> log));
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','AUDITOR')")
    public ApiResponse<Map<String, Object>> summary() {
        return ApiResponse.ok(Map.of(
                "totalEvents", repository.count(),
                "last24Hours", repository.countByOccurredAtAfter(Instant.now().minusSeconds(86400))));
    }

    private Instant parse(String value) {
        if (value == null || value.isBlank()) return null;
        try { return Instant.parse(value); } catch (DateTimeParseException ex) { return null; }
    }
}
