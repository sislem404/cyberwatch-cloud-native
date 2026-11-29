package com.cyberwatch.notification;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Client HTTP vers detection-service.
 * Dans le cluster, l'appel passe par les proxies Envoy d'Istio (mTLS),
 * sans que ce code ait à gérer le chiffrement.
 */
@Component
public class DetectionClient {

    private final RestClient detectionClient;

    public DetectionClient(RestClient.Builder builder,
                           @Value("${detection.url}") String detectionUrl) {
        this.detectionClient = builder.baseUrl(detectionUrl).build();
    }

    public List<Alert> fetchAlerts() {
        Alert[] alerts = detectionClient.get()
                .uri("/alerts")
                .retrieve()
                .body(Alert[].class);

        return alerts == null ? List.of() : List.of(alerts);
    }

    // Même format JSON que DetectionController.Alert
    public record Alert(Long eventId, String message) {}
}
