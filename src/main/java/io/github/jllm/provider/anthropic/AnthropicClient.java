package io.github.jllm.provider.anthropic;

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
import java.util.Iterator;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

public class AnthropicClient extends AbstractLlmClient {
    private static final String MESSAGES_ENDPOINT = "/messages";
    private static final String ANTHROPIC_VERSION = "2023-06-01";
    private static final int DEFAULT_MAX_TOKENS = 4096;
    
    private final ObjectMapper objectMapper;

    public AnthropicClient(ProviderConfig config, RetryConfig retryConfig) {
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
            log.debug("Anthropic request: {}", requestBody);

            HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(config.getBaseUrl() + MESSAGES_ENDPOINT))
                .header("Content-Type", "application/json")
                .header("x-api-key", config.getApiKey().orElseThrow(
                    () -> new AuthenticationException("API key is required for Anthropic", Provider.ANTHROPIC)))
                .header("anthropic-version", ANTHROPIC_VERSION)
                .timeout(config.getTimeout())
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            log.debug("Anthropic response status: {}", response.statusCode());

            return handleResponse(response);
        } catch (IOException e) {
            throw new LlmException("Network error communicating with Anthropic", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("Request to Anthropic was interrupted", e);
        }
    }

    @Override
    public Stream<StreamChunk> chatStream(ChatRequest request) {
        ChatRequest streamRequest = ChatRequest.builder()
            .model(request.getModel())
            .messages(request.getMessages())
            .temperature(request.getTemperature().orElse(null))
            .maxTokens(request.getMaxTokens().orElse(DEFAULT_MAX_TOKENS))
            .stream()
            .build();

        try {
            String requestBody = buildRequestBody(streamRequest);

            HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(config.getBaseUrl() + MESSAGES_ENDPOINT))
                .header("Content-Type", "application/json")
                .header("x-api-key", config.getApiKey().orElseThrow(
                    () -> new AuthenticationException("API key is required for Anthropic", Provider.ANTHROPIC)))
                .header("anthropic-version", ANTHROPIC_VERSION)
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
            Iterator<StreamChunk> iterator = new AnthropicStreamIterator(reader, objectMapper);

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
            throw new LlmException("Network error communicating with Anthropic", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("Request to Anthropic was interrupted", e);
        }
    }

    private String buildRequestBody(ChatRequest request) throws IOException {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("model", request.getModel().getModelId());
        root.put("max_tokens", request.getMaxTokens().orElse(DEFAULT_MAX_TOKENS));

        String systemMessage = null;
        ArrayNode messages = root.putArray("messages");
        
        for (Message msg : request.getMessages()) {
            if (msg.getRole() == Role.SYSTEM) {
                systemMessage = msg.getContent();
            } else {
                ObjectNode msgNode = messages.addObject();
                msgNode.put("role", msg.getRole().getValue());
                msgNode.put("content", msg.getContent());
            }
        }

        if (systemMessage != null) {
            root.put("system", systemMessage);
        }

        request.getTemperature().ifPresent(t -> root.put("temperature", t));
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
        
        StringBuilder contentBuilder = new StringBuilder();
        JsonNode contentArray = json.path("content");
        if (contentArray.isArray()) {
            for (JsonNode block : contentArray) {
                if ("text".equals(block.path("type").asText())) {
                    contentBuilder.append(block.path("text").asText(""));
                }
            }
        }
        String content = contentBuilder.toString();
        
        String stopReason = json.path("stop_reason").asText(null);

        JsonNode usageNode = json.path("usage");
        Usage usage = null;
        if (!usageNode.isMissingNode()) {
            usage = new Usage(
                usageNode.path("input_tokens").asInt(0),
                usageNode.path("output_tokens").asInt(0)
            );
        }

        return ChatResponse.builder()
            .id(id)
            .provider(Provider.ANTHROPIC)
            .model(model)
            .content(content)
            .usage(usage)
            .finishReason(stopReason)
            .build();
    }

    private LlmException handleError(int statusCode, String body) {
        String message = "Anthropic API error";
        String errorCode = null;
        
        try {
            JsonNode json = objectMapper.readTree(body);
            JsonNode error = json.path("error");
            message = error.path("message").asText(message);
            errorCode = error.path("type").asText(null);
        } catch (Exception e) {
            log.debug("Could not parse error response: {}", body);
        }

        return switch (statusCode) {
            case 401 -> new AuthenticationException(message, Provider.ANTHROPIC);
            case 429 -> new RateLimitException(message, Provider.ANTHROPIC);
            default -> new ProviderException(message, Provider.ANTHROPIC, statusCode, errorCode);
        };
    }

    private static class AnthropicStreamIterator implements Iterator<StreamChunk> {
        private final BufferedReader reader;
        private final ObjectMapper objectMapper;
        private StreamChunk next;
        private boolean done;

        AnthropicStreamIterator(BufferedReader reader, ObjectMapper objectMapper) {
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
                    JsonNode json = objectMapper.readTree(data);
                    String type = json.path("type").asText("");

                    switch (type) {
                        case "content_block_delta" -> {
                            JsonNode delta = json.path("delta");
                            String text = delta.path("text").asText(null);
                            if (text != null && !text.isEmpty()) {
                                next = StreamChunk.content(text);
                                return;
                            }
                        }
                        case "message_stop" -> {
                            done = true;
                            next = StreamChunk.done("end_turn");
                            return;
                        }
                        case "message_delta" -> {
                            String stopReason = json.path("delta").path("stop_reason").asText(null);
                            if (stopReason != null) {
                                done = true;
                                next = StreamChunk.done(stopReason);
                                return;
                            }
                        }
                    }
                }
                next = null;
            } catch (IOException e) {
                throw new LlmException("Error reading stream", e);
            }
        }
    }
}
