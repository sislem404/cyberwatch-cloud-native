package com.cyberwatch.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Cœur du service : interroge régulièrement detection-service et crée
 * une notification pour chaque NOUVELLE alerte.
 *
 * detection-service recalcule ses alertes à chaque appel sans les mémoriser :
 * c'est donc ici, grâce à la table "notifications", qu'on se souvient
 * des alertes déjà notifiées pour ne pas envoyer de doublons.
 */
@Component
public class AlertPoller {

    private static final Logger log = LoggerFactory.getLogger(AlertPoller.class);

    private final DetectionClient detectionClient;
    private final NotificationRepository repository;
    private final NotificationSender sender;

    public AlertPoller(DetectionClient detectionClient,
                       NotificationRepository repository,
                       NotificationSender sender) {
        this.detectionClient = detectionClient;
        this.repository = repository;
        this.sender = sender;
    }

    @Scheduled(initialDelayString = "${notification.initial-delay-ms:5000}",
               fixedDelayString = "${notification.poll-interval-ms}")
    public void pollAlerts() {
        try {
            int created = 0;

            for (DetectionClient.Alert alert : detectionClient.fetchAlerts()) {
                if (alert.eventId() == null || repository.existsByEventId(alert.eventId())) {
                    continue;
                }

                Notification notification = repository.save(
                        new Notification(alert.eventId(), alert.message()));

                if (sender.send(notification)) {
                    notification.markDelivered();
                    repository.save(notification);
                }
                created++;
            }

            if (created > 0) {
                log.info("{} nouvelle(s) notification(s) créée(s)", created);
            }
        } catch (DataIntegrityViolationException e) {
            // Deux réplicas ont traité la même alerte en même temps : la contrainte
            // unique sur eventId a empêché le doublon. Rien à faire.
            log.debug("Notification déjà existante : {}", e.getMessage());
        } catch (Exception e) {
            // detection-service indisponible (démarrage, redéploiement...) :
            // on réessaiera au prochain cycle.
            log.warn("Impossible de joindre detection-service : {}", e.getMessage());
        }
    }
}
