package com.insuretechx.notification;

import com.insuretechx.notification.dto.NotificationDtos.NotificationResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventPublisher {

    public static final String TOPIC = "insuretechx.notifications";
    private static final Logger log = LoggerFactory.getLogger(NotificationEventPublisher.class);

    @Autowired(required = false)
    private KafkaTemplate<String, Object> kafkaTemplate;
    @Autowired(required = false)
    private SimpMessagingTemplate ws;

    @Value("${insuretechx.messaging.kafka-enabled:false}")
    private boolean kafkaEnabled;

    public void publish(NotificationResponse notification) {
        try {
            if (ws != null) {
                ws.convertAndSend("/topic/notifications", notification);
                if (notification.recipient() != null && !notification.recipient().isBlank()) {
                    ws.convertAndSendToUser(notification.recipient(), "/queue/notifications", notification);
                }
            }
        } catch (Exception ex) {
            log.warn("WebSocket publish failed: {}", ex.getMessage());
        }
        if (!kafkaEnabled || kafkaTemplate == null) return;
        try {
            kafkaTemplate.send(TOPIC, String.valueOf(notification.id()), notification);
        } catch (Exception ex) {
            log.warn("Kafka publish failed for notification {}: {}", notification.id(), ex.getMessage());
        }
    }
}
