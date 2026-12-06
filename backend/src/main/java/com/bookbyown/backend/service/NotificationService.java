package com.bookbyown.backend.service;

import com.bookbyown.backend.config.AppProperties;
import com.bookbyown.backend.entity.DeviceToken;
import com.bookbyown.backend.entity.Notification;
import com.bookbyown.backend.entity.User;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.DeviceTokenRepository;
import com.bookbyown.backend.repository.NotificationRepository;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Persists notifications and fans them out to every registered device via FCM. */
@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private final NotificationRepository repository;
    private final DeviceTokenRepository deviceTokens;
    private final AppProperties properties;
    private final ObjectProvider<FirebaseMessaging> messaging;

    public NotificationService(NotificationRepository repository, DeviceTokenRepository deviceTokens,
                               AppProperties properties, ObjectProvider<FirebaseMessaging> messaging) {
        this.repository = repository;
        this.deviceTokens = deviceTokens;
        this.properties = properties;
        this.messaging = messaging;
    }

    @Transactional
    public void notify(User user, String title, String body, String type, Map<String, String> data) {
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setTitle(title);
        notification.setBody(body);
        notification.setType(type);
        notification.setData(data == null ? Map.of() : new HashMap<>(data));
        repository.save(notification);

        if (!properties.isFirebaseEnabled()) {
            log.info("[FCM DISABLED] {} -> {}: {}", type, user.getEmail(), body);
            return;
        }
        FirebaseMessaging fcm = messaging.getIfAvailable();
        if (fcm == null) return;
        List<DeviceToken> tokens = deviceTokens.findAllByUserId(user.getId());
        for (DeviceToken device : tokens) {
            Map<String, String> payload = new HashMap<>(data == null ? Map.of() : data);
            payload.putIfAbsent("type", type);
            Message message = Message.builder()
                    .setToken(device.getToken())
                    .setNotification(com.google.firebase.messaging.Notification.builder()
                            .setTitle(title).setBody(body).build())
                    .putAllData(payload)
                    .build();
            try {
                String messageId = fcm.send(message);
                log.debug("FCM sent {}", messageId);
            } catch (Exception ex) {
                log.warn("FCM send failed for user {}: {}", user.getId(), ex.getMessage());
            }
        }
    }

    @Transactional(readOnly = true)
    public Page<Notification> mine(Pageable pageable) {
        return repository.findByUserIdOrderByCreatedAtDesc(
                com.bookbyown.backend.security.CurrentUser.id(), pageable);
    }

    @Transactional
    public void markRead(Long id) {
        Notification n = repository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Notification not found"));
        if (!n.getUser().getId().equals(com.bookbyown.backend.security.CurrentUser.id()))
            throw ApiException.forbidden("Notification belongs to another user");
        n.setRead(true);
        repository.save(n);
    }
}
