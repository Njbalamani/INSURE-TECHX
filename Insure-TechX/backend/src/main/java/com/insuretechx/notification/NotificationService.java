package com.insuretechx.notification;

import com.insuretechx.common.ApiException;
import com.insuretechx.common.enums.NotificationType;
import com.insuretechx.common.enums.Role;
import com.insuretechx.notification.dto.NotificationDtos.CreateNotificationRequest;
import com.insuretechx.notification.dto.NotificationDtos.NotificationResponse;
import com.insuretechx.notification.entity.Notification;
import com.insuretechx.notification.repository.NotificationRepository;
import com.insuretechx.security.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@Transactional
public class NotificationService {

    public static final String CACHE_PREFIX = "insuretechx:notifications:unread:";
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository repository;
    private final NotificationEventPublisher publisher;
    private final com.insuretechx.identity.repository.UserRepository userRepository;

    @Autowired(required = false)
    private RedisTemplate<String, Object> redisTemplate;

    @Value("${insuretechx.messaging.redis-enabled:false}")
    private boolean redisEnabled;

    public NotificationService(NotificationRepository repository, NotificationEventPublisher publisher,
                               com.insuretechx.identity.repository.UserRepository userRepository) {
        this.repository = repository;
        this.publisher = publisher;
        this.userRepository = userRepository;
    }

    public NotificationResponse create(NotificationType type, String title, String message,
                                       String recipient, Long customerId, String entityType, Long entityId) {
        if ((recipient == null || recipient.isBlank()) && customerId == null) {
            throw ApiException.badRequest("Notification recipient or customerId is required");
        }
        Notification notification = new Notification();
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setRecipient(recipient);
        notification.setCustomerId(customerId);
        notification.setEntityType(entityType);
        notification.setEntityId(entityId);
        Notification saved = repository.save(notification);
        NotificationResponse response = toResponse(saved);
        publisher.publish(response);
        return response;
    }

    public NotificationResponse create(CreateNotificationRequest request) {
        return create(request.type(), request.title(), request.message(), request.recipient(), request.customerId(),
                request.entityType(), request.entityId());
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> myNotifications() {
        String username = SecurityUtils.currentUsername();
        if (SecurityUtils.isCustomer()) {
            return repository.findFor(null, currentCustomerId()).stream().map(this::toResponse).toList();
        }
        return repository.findFor(username, null).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> all() {
        requireStaff();
        return repository.findFor(null, null).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        String username = SecurityUtils.currentUsername();
        if (username == null) return 0;
        if (isRedisReady()) {
            try {
                Object cached = redisTemplate.opsForValue().get(CACHE_PREFIX + username);
                if (cached != null) return ((Number) cached).longValue();
            } catch (Exception ignored) { }
        }
        long count = SecurityUtils.isCustomer()
                ? repository.findFor(null, currentCustomerId()).stream()
                        .filter(n -> n.getReadAt() == null).count()
                : repository.countUnread(username);
        if (isRedisReady()) {
            try { redisTemplate.opsForValue().set(CACHE_PREFIX + username, count); } catch (Exception ignored) { }
        }
        return count;
    }

    public NotificationResponse markRead(Long id) {
        Notification notification = repository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Notification not found"));
        if (SecurityUtils.isCustomer()) {
            if (!idBelongsToCurrentCustomer(notification)) {
                throw ApiException.forbidden("Notification does not belong to current customer");
            }
        } else if (!java.util.Objects.equals(notification.getRecipient(), SecurityUtils.currentUsername())) {
            throw ApiException.forbidden("Notification does not belong to current user");
        }
        notification.setReadAt(Instant.now());
        notification.setStatus("READ");
        if (isRedisReady() && notification.getRecipient() != null) {
            try { redisTemplate.delete(CACHE_PREFIX + notification.getRecipient()); } catch (Exception ignored) { }
        }
        return toResponse(repository.save(notification));
    }

    public int markAllRead() {
        List<Notification> list = SecurityUtils.isCustomer()
                ? repository.findFor(null, currentCustomerId())
                : repository.findFor(SecurityUtils.currentUsername(), null);
        int count = 0;
        for (Notification notification : list) {
            if (notification.getReadAt() == null) {
                notification.setReadAt(Instant.now());
                notification.setStatus("READ");
                repository.save(notification);
                count++;
            }
        }
        return count;
    }

    @Scheduled(fixedDelay = 60000)
    public void processPending() {
        List<Notification> pending = repository.findByStatusAndScheduledAtBefore("PENDING", Instant.now());
        for (Notification notification : pending) {
            notification.setStatus("SENT");
            notification.setSentAt(Instant.now());
            repository.save(notification);
            publisher.publish(toResponse(notification));
        }
    }

    private Long currentCustomerId() {
        String username = SecurityUtils.currentUsername();
        if (username == null) return -1L;
        return userRepository.findByUsernameIgnoreCase(username)
                .map(com.insuretechx.identity.entity.User::getCustomerId)
                .orElse(-1L);
    }

    private boolean idBelongsToCurrentCustomer(Notification notification) {
        return notification.getCustomerId() != null
                && notification.getCustomerId().equals(currentCustomerId());
    }

    private void requireStaff() {
        if (!SecurityUtils.isInternalUser()) throw ApiException.forbidden("Staff access required");
    }

    private boolean isRedisReady() {
        return redisEnabled && redisTemplate != null;
    }

    private NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getMessage(), n.getRecipient(),
                n.getChannel(), n.getStatus(), n.getEntityType(), n.getEntityId(), n.getCreatedAt(), n.getSentAt(),
                n.getReadAt());
    }
}
