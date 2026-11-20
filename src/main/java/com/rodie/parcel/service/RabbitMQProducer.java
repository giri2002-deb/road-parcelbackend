package com.rodie.parcel.service;

import com.rodie.parcel.config.RabbitMQConfig;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.io.Serializable;

@Service
@RequiredArgsConstructor
@Slf4j
public class RabbitMQProducer {

    private final RabbitTemplate rabbitTemplate;

    @Getter
    @RequiredArgsConstructor
    public static class NotificationMessage implements Serializable {
        private static final long serialVersionUID = 1L;
        private final Long userId;
        private final String title;
        private final String message;
        private final String type;
    }

    public void sendNotification(Long userId, String title, String message, String type) {
        NotificationMessage msg = new NotificationMessage(userId, title, message, type);
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, "parcel.event.notification", msg);
            log.info("Successfully published notification event to RabbitMQ for user {}", userId);
        } catch (Exception e) {
            log.warn("Failed to publish notification to RabbitMQ, falling back to direct notification processing. Error: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }
}
