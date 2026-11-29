package com.cyberwatch.notification;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NotificationController {

    private final NotificationRepository repository;

    public NotificationController(NotificationRepository repository) {
        this.repository = repository;
    }

    // Exposé à l'extérieur par Traefik sur /notifications
    @GetMapping("/notifications")
    public List<Notification> getNotifications() {
        return repository.findAllByOrderByCreatedAtDesc();
    }
}
