package com.fitness.activityservice.service;

import com.fitness.activityservice.dto.ActivityRequest;
import com.fitness.activityservice.dto.ActivityResponse;
import com.fitness.activityservice.model.Activity;
import com.fitness.activityservice.repository.ActivityRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ActivityService {
    private final ActivityRepository activityrepository;
    private final UserValidateService userValidateService;
    private final KafkaTemplate<String, Activity> kafkaTemplate;
    @Value("${kafka.topic.name}")
    private String topicname;

    public ActivityResponse createActivity(ActivityRequest request) {
        Boolean validate = userValidateService.validateUser(request.getUserId());
        if(!validate){
            log.warn("Activity creation rejected for invalid userId={}", request.getUserId());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid user ID");
        }
        Activity activity = Activity.builder()
                .userId(request.getUserId())
                .type(request.getType())
                .duration(request.getDuration())
                .caloriesBurned(request.getCaloriesBurned())
                .startTime(request.getStartTime())
                .additonalmetrics(request.getAdditonalmetrics())
                .build();
        Activity savedactivity = activityrepository.save(activity);
        try {
            log.info("Sending activity event to Kafka topic={}, payload={}", topicname, savedactivity);
            kafkaTemplate.send(topicname, savedactivity.getUserId(), savedactivity);
            log.info("Activity event sent to Kafka successfully for userId={}, activityId={}", savedactivity.getUserId(), savedactivity.getId());
        } catch (Exception e) {
            log.error("Failed to send activity event to Kafka for activityId={}, userId={}", savedactivity.getId(), savedactivity.getUserId(), e);
        }
        return MapResponse(savedactivity);
    }


    public List<ActivityResponse> getActivitiesByUserId(String userId) {
        log.info("Fetching activities for userId={}", userId);
        return activityrepository.findAllByUserId(userId).stream()
                .map(this::MapResponse)
                .toList();
    }


    private ActivityResponse MapResponse(Activity savedactivity) {
        ActivityResponse response = new ActivityResponse();
        response.setId(savedactivity.getId());
        response.setUserId(savedactivity.getUserId());
        response.setType(savedactivity.getType());
        response.setStartTime(savedactivity.getStartTime());
        response.setAdditonalmetrics(savedactivity.getAdditonalmetrics());
        response.setDuration(savedactivity.getDuration());
        response.setCaloriesBurned(savedactivity.getCaloriesBurned());
        response.setCreatedAt(savedactivity.getCreatedAt());
        response.setUpdatedAt(savedactivity.getUpdatedAt());
        return response;
    }
}
