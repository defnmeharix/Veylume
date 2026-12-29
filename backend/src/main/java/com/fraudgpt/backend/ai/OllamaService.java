package com.fraudgpt.backend.ai;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.time.Instant;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Service
public class OllamaService {

        private static final Logger log =
        LoggerFactory.getLogger(OllamaService.class);

    private final RestClient restClient;
    private final URI chatUri;
    private final URI tagsUri;
    private final HttpClient httpClient;
    private final String defaultModel;
    private final String systemPrompt;
    private final ObjectMapper objectMapper;

    public OllamaService(
            @Value("${fraudgpt.ollama.url}") String ollamaUrl,
            @Value("${fraudgpt.ollama.model}") String defaultModel,
            @Value("${fraudgpt.ai.system-prompt}") Resource promptResource,
            ObjectMapper objectMapper)
            throws IOException {

        this.restClient = RestClient.builder()
                .baseUrl(ollamaUrl)
                .build();
        this.chatUri = URI.create(ollamaUrl.replaceAll("/+$", "") + "/api/chat");
        this.tagsUri = URI.create(ollamaUrl.replaceAll("/+$", "") + "/api/tags");
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        this.defaultModel = defaultModel;
        this.objectMapper = objectMapper;

        try (var inputStream = promptResource.getInputStream()) {
            this.systemPrompt = new String(
                    inputStream.readAllBytes(),
                    StandardCharsets.UTF_8
            );
        }
    }

    public String getDefaultModel() { return defaultModel; }

    public List<String> listModels() {
        Map<?, ?> response = restClient.get().uri("/api/tags").retrieve().body(Map.class);
        if (response == null || !(response.get("models") instanceof List<?> models)) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        for (Object item : models) {
            if (item instanceof Map<?, ?> model && model.get("name") != null) {
                names.add(model.get("name").toString());
            }
        }
        return names.stream().distinct().sorted().toList();
    }

    public boolean isModelAvailable(String model) {
        return model != null && listModels().contains(model);
    }

    public boolean isModelAvailableForAgent(String model) {
        if (model == null || model.isBlank()) {
            return false;
        }
        HttpRequest request = HttpRequest.newBuilder(tagsUri)
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build();
        final HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Ollama model check was interrupted", exception);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not reach the local Ollama service", exception);
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException(
                    "Ollama returned HTTP " + response.statusCode());
        }
        try {
            JsonNode models = objectMapper.readTree(response.body()).path("models");
            if (!models.isArray()) {
                throw new IllegalStateException("Ollama returned an invalid model list");
            }
            for (JsonNode item : models) {
                if (model.equals(item.path("name").stringValue())) {
                    return true;
                }
            }
            return false;
        } catch (JacksonException exception) {
            throw new IllegalStateException("Ollama returned an invalid model list", exception);
        }
    }

    // Standard non-streaming response
    public String generateResponse(String message) {

        return generateResponse(List.of(
                Map.of(
                        "role", "user",
                        "content", message
                )
        ));
    }

    public String generateResponse(List<Map<String, String>> history) {
        return generateResponse(history, defaultModel);
    }

    public String generateResponse(List<Map<String, String>> history, String model) {

        List<Map<String, String>> messages = new ArrayList<>();

        messages.add(Map.of(
                "role", "system",
                "content", systemPrompt
        ));

        messages.addAll(history);

        Map<String, Object> request = Map.of(
                "model", model,
                "messages", messages,
                "think", false,
                "stream", false
        );

        Map<?, ?> response = restClient.post()
                .uri("/api/chat")
                .body(request)
                .retrieve()
                .body(Map.class);

        if (response == null ||
                !(response.get("message") instanceof Map<?, ?> result)) {

            throw new IllegalStateException(
                    "Ollama returned an invalid response"
            );
        }

        Object content = result.get("content");

        if (content == null) {
            throw new IllegalStateException(
                    "Ollama returned empty message content"
            );
        }

        return content.toString();
    }

    public String generateStructuredResponse(
            String systemMessage,
            String userMessage,
            String model) throws InterruptedException {
        Map<String, Object> request = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "system", "content", systemMessage),
                        Map.of("role", "user", "content", userMessage)),
                "format", "json",
                "think", false,
                "stream", false,
                "options", Map.of("num_predict", 1024));

        final String requestBody;
        try {
            requestBody = objectMapper.writeValueAsString(request);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not encode Ollama request", exception);
        }

        HttpRequest httpRequest = HttpRequest.newBuilder(chatUri)
                .timeout(Duration.ofSeconds(90))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        final HttpResponse<String> response;
        try {
            response = httpClient.send(
                    httpRequest, HttpResponse.BodyHandlers.ofString());
        } catch (IOException exception) {
            throw new IllegalStateException("Could not reach the local Ollama service", exception);
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException(
                    "Ollama returned HTTP " + response.statusCode());
        }

        try {
            JsonNode result = objectMapper.readTree(response.body());
            if (result.has("error")) {
                throw new IllegalStateException(
                        "Ollama error: " + result.get("error").stringValue());
            }
            JsonNode content = result.path("message").path("content");
            if (content.isMissingNode() || content.isNull()
                    || content.stringValue().isBlank()) {
                throw new IllegalStateException(
                        "Ollama returned empty structured content");
            }
            return content.stringValue();
        } catch (JacksonException exception) {
            throw new IllegalStateException("Ollama returned invalid JSON", exception);
        }
    }

 // Streaming response from Ollama
public void streamResponse(
        List<Map<String, String>> history,
        Consumer<String> onToken) {
    streamResponse(history, defaultModel, onToken);
}

public void streamResponse(
        List<Map<String, String>> history,
        String model,
        Consumer<String> onToken) {

    long requestStart = System.nanoTime();

    List<Map<String, String>> messages = new ArrayList<>();

    messages.add(Map.of(
            "role", "system",
            "content", systemPrompt
    ));

    messages.addAll(history);

    Map<String, Object> request = Map.of(
            "model", model,
            "messages", messages,
            "think", false,
            "stream", true
    );

    log.info("[TIMING] Sending request to Ollama at {}", Instant.now());

    restClient.post()
            .uri("/api/chat")
            .body(request)
            .exchange((httpRequest, response) -> {

                if (!response.getStatusCode().is2xxSuccessful()) {
                    throw new IllegalStateException(
                            "Ollama returned HTTP " + response.getStatusCode()
                    );
                }

                boolean firstLineReceived = false;
                boolean firstContentReceived = false;

                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(
                                response.getBody(),
                                StandardCharsets.UTF_8
                        ))) {

                    String line;

                    while ((line = reader.readLine()) != null) {

                        if (line.isBlank()) {
                            continue;
                        }

                        if (!firstLineReceived) {
                            firstLineReceived = true;
                            log.info("[TIMING] First Ollama response line received");

                            long elapsed = (System.nanoTime() - requestStart)
                                    / 1_000_000;

                            log.info(
                                    "[TIMING] First Ollama response line received: {} | Elapsed: {} ms",
                                    Instant.now(),
                                    elapsed
                            );
                        }

                        JsonNode json = objectMapper.readTree(line);

                        if (json.has("error")) {
                            throw new IllegalStateException(
                                    json.get("error").stringValue()
                            );
                        }

                        JsonNode content = json.path("message")
                                .path("content");

                        if (!content.isMissingNode() &&
                                !content.isNull()) {

                            String token = content.stringValue();

                            if (!token.isEmpty()) {

                                if (!firstContentReceived) {
                                    firstContentReceived = true;

                                    long elapsed = (System.nanoTime()
                                            - requestStart) / 1_000_000;

                                    log.info(
                                            "[TIMING] First visible content token received: {} | Elapsed: {} ms",
                                            Instant.now(),
                                            elapsed
                                    );
                                }

                                onToken.accept(token);
                            }
                        }
                    }
                }

                long totalElapsed = (System.nanoTime() - requestStart)
                        / 1_000_000;

                log.info(
                        "[TIMING] Ollama stream completed at {} | Total: {} ms",
                        Instant.now(),
                        totalElapsed
                );

                return null;
            });
}
    }