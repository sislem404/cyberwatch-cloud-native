package com.cyberwatch.detection;

import java.util.HashSet;
import java.util.Set;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class AlertScheduler {

    private final DetectionController detectionController;
    private final AlertProducer alertProducer;

    private final Set<Integer> publishedAlerts = new HashSet<>();

    public AlertScheduler(DetectionController detectionController,
                          AlertProducer alertProducer) {
        this.detectionController = detectionController;
        this.alertProducer = alertProducer;
    }

    @Scheduled(fixedDelay = 10000)
    public void detectAndPublish() {

        for (var alert : detectionController.getAlerts()) {

            if (!publishedAlerts.contains(alert.eventId())) {

                alertProducer.publish(alert).join();

                publishedAlerts.add(alert.eventId());
            }
        }
    }
}