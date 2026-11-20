package com.rodie.parcel.service;

import com.rodie.parcel.entity.Notification;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.NotificationRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final RabbitMQProducer rabbitMQProducer;

    @Transactional(readOnly = true)
    public List<Notification> getMyNotifications(String username) {
        User user = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found")));

        return notificationRepository.findByUserId(user.getId());
    }

    @Transactional
    public Notification markAsRead(Long id, String username) {
        User user = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found")));

        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Notification not found"));

        if (!notification.getUser().getId().equals(user.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("You are not authorized to view this notification");
        }

        notification.setStatus("READ");
        return notificationRepository.save(notification);
    }

    @Transactional
    public void markAllAsRead(String username) {
        User user = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found")));

        List<Notification> notifications = notificationRepository.findByUserId(user.getId());
        for (Notification notification : notifications) {
            notification.setStatus("READ");
        }
        notificationRepository.saveAll(notifications);
    }

    @Transactional
    public void sendNotification(Long userId, String title, String message, String type) {
        try {
            rabbitMQProducer.sendNotification(userId, title, message, type);
            log.info("Notification sent via RabbitMQ for user ID: {}", userId);
        } catch (Exception e) {
            log.warn("RabbitMQ offline, processing notification synchronously: {}", e.getMessage());
            User user = userRepository.findById(userId).orElse(null);
            if (user != null) {
                Notification notification = Notification.builder()
                        .user(user)
                        .title(title)
                        .message(message)
                        .notificationType(type)
                        .channel("IN_APP")
                        .status("UNREAD")
                        .build();
                notificationRepository.save(notification);
            }
        }
    }
}
