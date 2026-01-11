package io.github.jllm.provider.openai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.github.jllm.client.AbstractLlmClient;
import io.github.jllm.config.ProviderConfig;
import io.github.jllm.config.RetryConfig;
import io.github.jllm.exception.*;
import io.github.jllm.model.*;
import io.github.jllm.provider.Provider;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Iterator;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

public class OpenAiClient extends AbstractLlmClient {
    private static final String CHAT_ENDPOINT = "/chat/completions";
    private final ObjectMapper objectMapper;

    public OpenAiClient(ProviderConfig config, RetryConfig retryConfig) {
        super(config, retryConfig);
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        return executeWithRetry(() -> doChat(request));
    }

    private ChatResponse doChat(ChatRequest request) {
        try {
            String requestBody = buildRequestBody(request);
            log.debug("OpenAI request: {}", requestBody);

            HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(config.getBaseUrl() + CHAT_ENDPOINT))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + config.getApiKey().orElseThrow(
                    () -> new AuthenticationException("API key is required for OpenAI", Provider.OPENAI)))
                .timeout(config.getTimeout())
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            log.debug("OpenAI response status: {}", response.statusCode());

            return handleResponse(response);
        } catch (IOException e) {
            throw new LlmException("Network error communicating with OpenAI", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("Request to OpenAI was interrupted", e);
        }
    }

    @Override
    public Stream<StreamChunk> chatStream(ChatRequest request) {
        ChatRequest streamRequest = ChatRequest.builder()
            .model(request.getModel())
            .messages(request.getMessages())
            .temperature(request.getTemperature().orElse(null))
            .maxTokens(request.getMaxTokens().orElse(null))
            .stream()
            .build();

        try {
            String requestBody = buildRequestBody(streamRequest);

            HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(config.getBaseUrl() + CHAT_ENDPOINT))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + config.getApiKey().orElseThrow(
                    () -> new AuthenticationException("API key is required for OpenAI", Provider.OPENAI)))
                .timeout(config.getTimeout())
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

            HttpResponse<java.io.InputStream> response = httpClient.send(httpRequest, 
                HttpResponse.BodyHandlers.ofInputStream());

            if (response.statusCode() != 200) {
                String body = new String(response.body().readAllBytes());
                throw handleError(response.statusCode(), body);
            }

            BufferedReader reader = new BufferedReader(new InputStreamReader(response.body()));
            Iterator<StreamChunk> iterator = new OpenAiStreamIterator(reader, objectMapper);

            return StreamSupport.stream(
                Spliterators.spliteratorUnknownSize(iterator, Spliterator.ORDERED | Spliterator.NONNULL),
                false
            ).onClose(() -> {
                try {
                    reader.close();
                } catch (IOException e) {
                    log.warn("Error closing stream reader", e);
                }
            });

        } catch (IOException e) {
            throw new LlmException("Network error communicating with OpenAI", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("Request to OpenAI was interrupted", e);
        }
    }

    private String buildRequestBody(ChatRequest request) throws IOException {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("model", request.getModel().getModelId());

        ArrayNode messages = root.putArray("messages");
        for (Message msg : request.getMessages()) {
            ObjectNode msgNode = messages.addObject();
            msgNode.put("role", msg.getRole().getValue());
            msgNode.put("content", msg.getContent());
        }

        request.getTemperature().ifPresent(t -> root.put("temperature", t));
        request.getMaxTokens().ifPresent(m -> root.put("max_tokens", m));
        request.getTopP().ifPresent(t -> root.put("top_p", t));
        
        if (request.isStream()) {
            root.put("stream", true);
        }

        return objectMapper.writeValueAsString(root);
    }

    private ChatResponse handleResponse(HttpResponse<String> response) throws IOException {
        String body = response.body();
        
        if (response.statusCode() != 200) {
            throw handleError(response.statusCode(), body);
        }

        JsonNode json = objectMapper.readTree(body);
        
        String id = json.path("id").asText(null);
        String model = json.path("model").asText(null);
        
        JsonNode choice = json.path("choices").get(0);
        String content = choice.path("message").path("content").asText("");
        String finishReason = choice.path("finish_reason").asText(null);

        JsonNode usageNode = json.path("usage");
        Usage usage = null;
        if (!usageNode.isMissingNode()) {
            usage = new Usage(
                usageNode.path("prompt_tokens").asInt(0),
                usageNode.path("completion_tokens").asInt(0),
                usageNode.path("total_tokens").asInt(0)
            );
        }

        long created = json.path("created").asLong(0);
        Instant createdAt = created > 0 ? Instant.ofEpochSecond(created) : Instant.now();

        return ChatResponse.builder()
            .id(id)
            .provider(Provider.OPENAI)
            .model(model)
            .content(content)
            .usage(usage)
            .finishReason(finishReason)
            .createdAt(createdAt)
            .build();
    }

    private LlmException handleError(int statusCode, String body) {
        String message = "OpenAI API error";
        String errorCode = null;
        
        try {
            JsonNode json = objectMapper.readTree(body);
            JsonNode error = json.path("error");
            message = error.path("message").asText(message);
            errorCode = error.path("code").asText(null);
        } catch (Exception e) {
            log.debug("Could not parse error response: {}", body);
        }

        return switch (statusCode) {
            case 401 -> new AuthenticationException(message, Provider.OPENAI);
            case 429 -> new RateLimitException(message, Provider.OPENAI);
            default -> new ProviderException(message, Provider.OPENAI, statusCode, errorCode);
        };
    }

    private static class OpenAiStreamIterator implements Iterator<StreamChunk> {
        private final BufferedReader reader;
        private final ObjectMapper objectMapper;
        private StreamChunk next;
        private boolean done;

        OpenAiStreamIterator(BufferedReader reader, ObjectMapper objectMapper) {
            this.reader = reader;
            this.objectMapper = objectMapper;
            advance();
        }

        @Override
        public boolean hasNext() {
            return next != null;
        }

        @Override
        public StreamChunk next() {
            StreamChunk current = next;
            advance();
            return current;
        }

        private void advance() {
            if (done) {
                next = null;
                return;
            }

            try {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isEmpty()) continue;
                    if (!line.startsWith("data: ")) continue;
                    
                    String data = line.substring(6);
                    if ("[DONE]".equals(data)) {
                        done = true;
                        next = StreamChunk.done("stop");
                        return;
                    }

                    JsonNode json = objectMapper.readTree(data);
                    JsonNode delta = json.path("choices").get(0).path("delta");
                    String content = delta.path("content").asText(null);
                    String finishReason = json.path("choices").get(0).path("finish_reason").asText(null);

                    if (content != null && !content.isEmpty()) {
                        next = new StreamChunk(
                            json.path("id").asText(null),
                            content,
                            finishReason,
                            finishReason != null
                        );
                        return;
                    }
                    
                    if (finishReason != null) {
                        done = true;
                        next = StreamChunk.done(finishReason);
                        return;
                    }
                }
                next = null;
            } catch (IOException e) {
                throw new LlmException("Error reading stream", e);
            }
        }
    }
}
