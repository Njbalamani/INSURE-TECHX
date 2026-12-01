package com.insuretechx.notification.dto;

import com.insuretechx.common.enums.NotificationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class NotificationDtos {

    private NotificationDtos() { }

    public record NotificationResponse(Long id, NotificationType type, String title, String message,
                                       String recipient, String channel, String status, String entityType,
                                       Long entityId, Instant createdAt, Instant sentAt, Instant readAt) { }

    public record CreateNotificationRequest(String recipient, Long customerId,
                                            @NotNull NotificationType type,
                                            @NotBlank @Size(max = 200) String title,
                                            @NotBlank String message,
                                            String channel, String entityType, Long entityId,
                                            Instant scheduledAt) { }
}
