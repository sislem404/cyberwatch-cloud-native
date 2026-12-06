package com.cyberwatch.notification;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

@Service
public class AlertConsumer {

    private final NotificationRepository repository;
    private final NotificationSender sender;
    private final JsonMapper jsonMapper;

    public AlertConsumer(NotificationRepository repository,
                         NotificationSender sender,
                         JsonMapper jsonMapper) {
        this.repository = repository;
        this.sender = sender;
        this.jsonMapper = jsonMapper;
    }

    @KafkaListener(topics = "alerts")
    public void consume(String message) {

        Alert alert = jsonMapper.readValue(message, Alert.class);

        if (alert.eventId() == null ||
                repository.existsByEventId(alert.eventId())) {
            return;
        }

        Notification notification = repository.save(
                new Notification(alert.eventId(), alert.message()));

        if (sender.send(notification)) {
            notification.markDelivered();
            repository.save(notification);
        }
    }

    public record Alert(Long eventId, String message) {}
}
