package com.cyberwatch.detection;

import java.util.concurrent.CompletableFuture;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import tools.jackson.databind.json.JsonMapper;

@Service
public class AlertProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;

    public AlertProducer(KafkaTemplate<String, String> kafkaTemplate,
                         JsonMapper jsonMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.jsonMapper = jsonMapper;
    }

    public CompletableFuture<SendResult<String, String>> publish(
            DetectionController.Alert alert) {

        String key = String.valueOf(alert.eventId());
        String message = jsonMapper.writeValueAsString(alert);

        return kafkaTemplate.send("alerts", key, message);
    }
}