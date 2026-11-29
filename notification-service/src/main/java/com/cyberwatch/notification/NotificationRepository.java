package com.cyberwatch.notification;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

// Spring Data génère l'implémentation à partir du nom des méthodes.
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    boolean existsByEventId(Long eventId);

    List<Notification> findAllByOrderByCreatedAtDesc();
}
