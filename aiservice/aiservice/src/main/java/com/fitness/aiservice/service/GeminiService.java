package com.fitness.aiservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class GeminiService {

    private final WebClient webClient;

    @Value("${gemini.api.url}")
    private String geminiUrl;

    @Value("${gemini.api.key}")
    private String geminiApiKey;

    public GeminiService() {
        this.webClient = WebClient.builder().build();
    }

    public String getRecommendations(String details) {
        Map<String, Object> requestBody = Map.of(
                "contents", new Object[]{
                        Map.of(
                                "parts", new Object[]{
                                        Map.of("text", details)
                                }
                        )
                }
        );

         try {
             String response = webClient.post()
                    .uri(geminiUrl)
                    .header("Content-Type", "application/json")
                    .header("X-goog-api-key", geminiApiKey)
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();
             if (response == null || response.isBlank()) {
                 throw new IllegalStateException("Gemini returned an empty response");
             }
             return response;
         } catch (WebClientResponseException exception) {
             if (exception.getStatusCode().is4xxClientError()
                     && exception.getStatusCode().value() != 429) {
                 throw new IllegalArgumentException(
                         "Gemini rejected the recommendation request", exception);
             }
             throw exception;
         }
    }
}