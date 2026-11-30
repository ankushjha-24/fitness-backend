package com.fitness.aiservice.service;

import com.fitness.aiservice.model.Activity;
import com.fitness.aiservice.model.Recommendation;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@Service
@AllArgsConstructor
@Slf4j
public class ActivityAiService {
    private final GeminiService geminiService;

    public Recommendation generateRecommendations(Activity activity){
        String prompt = createPromptForActivity(activity);
        String aiResponse = geminiService.getRecommendations(prompt);
        log.info("Gemini API response: " + aiResponse);
        if(aiResponse == null) {
            log.info("No response found for activity: {}", activity);
            return createdefaultRecommendation(activity);
        }
        return processAiResponse(activity, aiResponse);
    }

    private Recommendation processAiResponse(Activity activity, String aiResponse) {
        try{
            if (aiResponse == null || aiResponse.contains("\"status\":\s*\"UNAVAILABLE\"") || aiResponse.contains("high demand") || aiResponse.contains("currently experiencing high demand")) {
                log.warn("Gemini model unavailable for activityId={} : {}", activity.getId(), aiResponse);
                return createdefaultRecommendation(activity);
            }

            ObjectMapper mapper = new ObjectMapper();
            JsonNode rootNode = mapper.readTree(aiResponse);
            JsonNode textNode = rootNode.path("candidates")
                    .get(0)
                    .path("content")
                    .get("parts")
                    .get(0)
                    .path("text");
            String jsonContent = textNode.asText()
                    .replace("json\\n", "")
                    .replace("\n", "")
                    .trim();
            log.info("aiResponse2 {}",jsonContent);
            JsonNode resultJson = mapper.readTree(jsonContent);
            JsonNode resultTextNode = resultJson.path("analysis");
            StringBuilder fullAnalysis = new StringBuilder();
            addAnalysisSection(fullAnalysis,resultTextNode, "overall","OverAll");
            addAnalysisSection(fullAnalysis,resultTextNode, "pace","Pace");
            addAnalysisSection(fullAnalysis,resultTextNode, "heartRate","heartRate");
            addAnalysisSection(fullAnalysis,resultTextNode, "caloriesBurned","Calories Burned");

            List<String> improvements = extractImprovements(resultJson.path("improvements"));
            List<String> suggestions = extractsuggestions(resultJson.path("suggestions"));
            List<String> safetyGuideLines = extractSafetyGuidelines(resultJson.path("safety"));
            return Recommendation.builder()
                    .id(activity.getId())
                    .activityId(activity.getId())
                    .userId(activity.getUserId())
                    .type(activity.getType().toString())
                    .improvements(improvements)
                    .suggestions(suggestions)
                    .safety(safetyGuideLines)
                    .recommendation(fullAnalysis.toString().trim())
                    .createdAt(LocalDateTime.now())
                    .build();


        } catch (Exception e) {
            e.printStackTrace();
            return createdefaultRecommendation(activity);
        }

    }

    private Recommendation createdefaultRecommendation(Activity activity) {
        if (activity == null) {
            return Recommendation.builder()
                    .type("UNKNOWN")
                    .improvements(Collections.singletonList("continue with your current routine"))
                    .suggestions(Collections.singletonList("Consider consulting a fitness consultant"))
                    .safety(Arrays.asList(
                            "Always warm up before exercise",
                            "Stay hydrated",
                            "Listen to your body"
                    ))
                    .recommendation("Unable to generate detailed analysis")
                    .createdAt(LocalDateTime.now())
                    .build();
        }

        return Recommendation.builder()
                .id(activity.getId())
                .activityId(activity.getId())
                .userId(activity.getUserId())
                .type(activity.getType() == null ? "UNKNOWN" : activity.getType().toString())
                .improvements(Collections.singletonList("continue with your current routine"))
                .suggestions(Collections.singletonList("Consider consulting a fitness consultant"))
                .safety(Arrays.asList(
                        "Always warm up before exercise",
                        "Stay hydrated",
                        "Listen to your body"
                ))
                .recommendation("Unable to generate detailed analysis")
                .createdAt(LocalDateTime.now())
                .build();
    }

    private List<String> extractSafetyGuidelines(JsonNode safetyNode) {
        List<String> safety = new ArrayList<>();
        if (safetyNode.isArray()) {
            safetyNode.forEach(item -> safety.add(item.asText()));
        };
        return safety.isEmpty()?
                Collections.singletonList("No Safety guideline"):
                safety;
    }

    private List<String> extractsuggestions(JsonNode suggestionNode) {
        List<String> suggestions = new ArrayList<>();
        if (suggestionNode.isArray()) {
            suggestionNode.forEach(suggestion -> {
                String workout = suggestion.path("workout").asText();
                String description = suggestion.path("description").asText();
                suggestions.add(String.format("%s: %s", workout, description));
            });
        }
        return suggestions.isEmpty()?
                Collections.singletonList("No Specific suggestions found") :
                suggestions;

    }

    private List<String> extractImprovements(JsonNode improvementNode) {
        List<String> improvements = new ArrayList<>();
        if (improvementNode.isArray()) {
            improvementNode.forEach(improvment -> {
                String area = improvment.path("area").asText();
                String details = improvment.path("recommendation").asText();
                improvements.add(String.format("%s: %s", area, details));
            });
        }
            return improvements.isEmpty()?
                Collections.singletonList("No Specific Improvement"):
                improvements;

    }

    private void addAnalysisSection(StringBuilder fullAnalysis, JsonNode resultTextNode, String key, String prefix) {
        if(!resultTextNode.path(key).isMissingNode()){
            fullAnalysis.append(prefix)
                    .append(resultTextNode.path(key).asText())
                    .append(" \n \n");
        }
    }

    private String createPromptForActivity(Activity activity) {
        return String.format("""
            Analyze this fitness activity and provide detailed recommendations in the following EXACT JSON format:

            {
                "analysis": {
                    "overall": "Overall analysis here",
                    "pace": "Pace analysis here",
                    "heartRate": "Heart rate analysis here",
                    "caloriesBurned": "Calories analysis here"
                },
                "improvements": [
                    {
                        "area": "Area to improve",
                        "recommendation": "Detailed recommendation"
                    }
                ],
                "suggestions": [
                    {
                        "workout": "Workout name",
                        "description": "Detailed workout description"
                    }
                ],
                "safety": [
                    "Safety point 1",
                    "Safety point 2"
                ]
            }

            Analyze this activity:
            Activity Type: %s
            Duration: %d minutes
            Calories Burned: %d
            Additional Metrics: %s

            Provide detailed analysis focusing on performance, improvements, next workout suggestions, and safety guidelines.
            Ensure the response follows the EXACT JSON format shown above.
            """,
                activity.getType(),
                activity.getDuration(),
                activity.getCaloriesBurned(),
                activity.getAdditonalmetrics()
        );
    }
}
