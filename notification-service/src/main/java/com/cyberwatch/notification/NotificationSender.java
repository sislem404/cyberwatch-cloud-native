package com.cyberwatch.notification;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Transmet une notification vers l'extérieur.
 * - Toujours : une ligne dans les logs du pod (kubectl logs).
 * - Si NOTIFICATION_WEBHOOK_URL est défini : un POST vers ce webhook
 *   (format Discord : {"content": "..."}).
 */
@Component
public class NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(NotificationSender.class);

    private final RestClient webhookClient;
    private final String webhookUrl;

    public NotificationSender(RestClient.Builder builder,
                              @Value("${notification.webhook-url:}") String webhookUrl) {
        this.webhookClient = builder.build();
        this.webhookUrl = webhookUrl;
    }

    /** @return true si la notification a été transmise */
    public boolean send(Notification notification) {
        String text = "[CyberWatch] " + notification.getMessage()
                + " (événement #" + notification.getEventId() + ")";

        log.warn("NOTIFICATION {}", text);

        if (webhookUrl == null || webhookUrl.isBlank()) {
            return true;
        }

        try {
            webhookClient.post()
                    .uri(webhookUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("content", text))
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (Exception e) {
            log.error("Échec de l'envoi au webhook : {}", e.getMessage());
            return false;
        }
    }
}
