package com.insuretechx.notification;

import com.insuretechx.notification.dto.NotificationDtos.NotificationResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "insuretechx.messaging.kafka-enabled", havingValue = "true")
public class NotificationKafkaListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationKafkaListener.class);

    @KafkaListener(topics = NotificationEventPublisher.TOPIC, groupId = "insuretechx-notifications")
    public void onEvent(NotificationResponse notification) {
        log.info("Processed notification event {}: {}", notification.id(), notification.title());
    }
}
