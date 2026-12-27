package com.Krikbuzz.main.cricket;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;

@Service
public class CricketDataService {

    private final RestClient restClient;
    private final String apiKey;

    private static final Duration CACHE_DURATION =
            Duration.ofMinutes(20);

    private JsonNode cachedResponse;
    private Instant cachedAt = Instant.EPOCH;

    public CricketDataService(
            @Value("${cricketdata.api-key:}") String apiKey,
            @Value("${cricketdata.base-url:https://api.cricapi.com}")
            String baseUrl) {

        this.apiKey = apiKey;
        this.restClient = RestClient.create(baseUrl);
    }

    public synchronized JsonNode getCurrentMatches() {

        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Cricket API key is not configured."
            );
        }

        if (cachedResponse != null &&
                Duration.between(cachedAt, Instant.now())
                        .compareTo(CACHE_DURATION) < 0) {
            return cachedResponse.deepCopy();
        }

        try {
            JsonNode response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/v1/currentMatches")
                            .queryParam("apikey", apiKey)
                            .queryParam("offset", 0)
                            .build())
                    .retrieve()
                    .body(JsonNode.class);

            if (response == null ||
                    "failure".equalsIgnoreCase(
                            response.path("status").asText())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "CricketData API returned an unsuccessful response."
                );
            }

            cachedResponse = response;
            cachedAt = Instant.now();

            return response.deepCopy();

        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to fetch cricket data. Please try again later."
            );
        }
    }
}