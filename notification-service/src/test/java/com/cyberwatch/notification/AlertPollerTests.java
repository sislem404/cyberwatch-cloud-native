package com.cyberwatch.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

// Base H2 en mémoire à la place de PostgreSQL, et detection-service simulé (mock).
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "notification.initial-delay-ms=3600000",
        "notification.poll-interval-ms=3600000"
})
class AlertPollerTests {

    @Autowired
    private AlertPoller poller;

    @Autowired
    private NotificationRepository repository;

    @MockitoBean
    private DetectionClient detectionClient;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    @Test
    void createsOneNotificationPerAlertWithoutDuplicates() {
        when(detectionClient.fetchAlerts()).thenReturn(List.of(
                new DetectionClient.Alert(1L, "Connexion échouée détectée"),
                new DetectionClient.Alert(2L, "Connexion échouée détectée")));

        poller.pollAlerts();
        poller.pollAlerts(); // second passage : mêmes alertes, aucun doublon attendu

        assertThat(repository.count()).isEqualTo(2);
        assertThat(repository.findAll()).allMatch(Notification::isDelivered);
    }

    @Test
    void survivesWhenDetectionServiceIsDown() {
        when(detectionClient.fetchAlerts()).thenThrow(new RuntimeException("connection refused"));

        poller.pollAlerts();

        assertThat(repository.count()).isZero();
    }
}
