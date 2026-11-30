package com.fitness.aiservice.service;

import com.fitness.aiservice.model.Activity;
import com.fitness.aiservice.model.Recommendation;
import com.fitness.aiservice.repository.RecommendationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.BackOff;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.stereotype.Service;
import org.springframework.messaging.handler.annotation.Header;

@Service
@RequiredArgsConstructor
@Slf4j
public class ActivityListener {
    private final ActivityAiService activityAiService;
    private final RecommendationRepository recommendationRepository;

    @RetryableTopic(
            attempts = "4",
            backOff  = @BackOff(delay = 1000, multiplier = 2.0, maxDelay = 10000),
            exclude = IllegalArgumentException.class)
    @KafkaListener(topics = "${kafka.topic.name}", groupId = "activity-processor-group")
    public void processActivity(Activity activity) {
        if (activity == null || activity.getId() == null || activity.getId().isBlank()) {
            throw new IllegalArgumentException("Activity event must include an id");
        }

        try {
            Thread.sleep(30000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted before processing activity event", e);
        }

        Recommendation recommendation = activityAiService.generateRecommendations(activity);
        recommendationRepository.save(recommendation);
        log.info("Recommendation saved for activityId={}", recommendation.getActivityId());
    }

    @DltHandler
    public void handleDeadLetter(
            Activity activity,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic) {
        log.error("Activity event moved to dead-letter topic={} activityId={}",
                topic, activity == null ? "unknown" : activity.getId());
    }
}
