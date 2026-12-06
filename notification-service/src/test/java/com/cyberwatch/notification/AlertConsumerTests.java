package com.cyberwatch.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.kafka.listener.auto-startup=false",
        "notification.webhook-url="
})
class AlertConsumerTests {

    @Autowired
    private AlertConsumer consumer;

    @Autowired
    private NotificationRepository repository;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    @Test
    void createsNotificationsWithoutDuplicates() {
        String alert1 = """
                {"eventId":1,"message":"Failed login detected"}
                """;

        String alert2 = """
                {"eventId":2,"message":"Failed login detected"}
                """;

        consumer.consume(alert1);
        consumer.consume(alert2);

        consumer.consume(alert1);
        consumer.consume(alert2);

        assertThat(repository.count()).isEqualTo(2);
        assertThat(repository.findAll())
                .allMatch(Notification::isDelivered);
    }

    @Test
    void ignoresAlertWithoutEventId() {
        consumer.consume("""
                {"eventId":null,"message":"Invalid alert"}
                """);

        assertThat(repository.count()).isZero();
    }
}