package com.insuretechx.notification;

import com.insuretechx.common.ApiResponse;
import com.insuretechx.notification.dto.NotificationDtos.CreateNotificationRequest;
import com.insuretechx.notification.dto.NotificationDtos.NotificationResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@CrossOrigin
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) { this.service = service; }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<NotificationResponse>> mine() { return ApiResponse.ok(service.myNotifications()); }

    @GetMapping("/all")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AUDITOR')")
    public ApiResponse<List<NotificationResponse>> all() { return ApiResponse.ok(service.all()); }

    @GetMapping("/unread-count")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Long>> unread() {
        return ApiResponse.ok(Map.of("count", service.unreadCount()));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','UNDERWRITER','CLAIMS_OFFICER','FINANCE_OFFICER')")
    public ApiResponse<NotificationResponse> create(@Valid @RequestBody CreateNotificationRequest request) {
        return ApiResponse.ok("Notification created", service.create(request));
    }

    @PatchMapping("/{id}/read")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<NotificationResponse> read(@PathVariable Long id) {
        return ApiResponse.ok(service.markRead(id));
    }

    @PatchMapping("/read-all")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Integer>> readAll() {
        return ApiResponse.ok(Map.of("updated", service.markAllRead()));
    }
}
