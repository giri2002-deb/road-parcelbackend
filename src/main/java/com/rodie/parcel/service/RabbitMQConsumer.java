package com.rodie.parcel.service;

import com.rodie.parcel.config.RabbitMQConfig;
import com.rodie.parcel.entity.Notification;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.NotificationRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class RabbitMQConsumer {

    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;

    @RabbitListener(queues = RabbitMQConfig.QUEUE)
    public void consumeNotification(RabbitMQProducer.NotificationMessage message) {
        log.info("Received notification event from RabbitMQ for user {}", message.getUserId());
        try {
            User user = userRepository.findById(message.getUserId()).orElse(null);
            if (user != null) {
                Notification notification = Notification.builder()
                        .user(user)
                        .title(message.getTitle())
                        .message(message.getMessage())
                        .notificationType(message.getType())
                        .channel("IN_APP")
                        .status("UNREAD")
                        .build();
                notificationRepository.save(notification);
                log.info("Successfully persisted notification ID={} to database for user {}", notification.getId(), user.getEmail());
            } else {
                log.error("User with ID={} not found for received notification", message.getUserId());
            }
        } catch (Exception e) {
            log.error("Failed to process consumed notification: {}", e.getMessage(), e);
        }
    }
}
