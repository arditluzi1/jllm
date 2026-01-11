package io.github.jllm.provider.ollama;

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

public class OllamaClient extends AbstractLlmClient {
    private static final String CHAT_ENDPOINT = "/chat";
    private final ObjectMapper objectMapper;

    public OllamaClient(ProviderConfig config, RetryConfig retryConfig) {
        super(config, retryConfig);
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        return executeWithRetry(() -> doChat(request));
    }

    private ChatResponse doChat(ChatRequest request) {
        try {
            String requestBody = buildRequestBody(request, false);
            log.debug("Ollama request: {}", requestBody);

            HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(config.getBaseUrl() + CHAT_ENDPOINT))
                .header("Content-Type", "application/json")
                .timeout(config.getTimeout())
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            log.debug("Ollama response status: {}", response.statusCode());

            return handleResponse(response);
        } catch (IOException e) {
            throw new LlmException("Network error communicating with Ollama. Is Ollama running?", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("Request to Ollama was interrupted", e);
        }
    }

    @Override
    public Stream<StreamChunk> chatStream(ChatRequest request) {
        try {
            String requestBody = buildRequestBody(request, true);

            HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(config.getBaseUrl() + CHAT_ENDPOINT))
                .header("Content-Type", "application/json")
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
            Iterator<StreamChunk> iterator = new OllamaStreamIterator(reader, objectMapper);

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
            throw new LlmException("Network error communicating with Ollama. Is Ollama running?", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("Request to Ollama was interrupted", e);
        }
    }

    private String buildRequestBody(ChatRequest request, boolean stream) throws IOException {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("model", request.getModel().getModelId());
        root.put("stream", stream);

        ArrayNode messages = root.putArray("messages");
        for (Message msg : request.getMessages()) {
            ObjectNode msgNode = messages.addObject();
            msgNode.put("role", msg.getRole().getValue());
            msgNode.put("content", msg.getContent());
        }

        ObjectNode options = root.putObject("options");
        request.getTemperature().ifPresent(t -> options.put("temperature", t));
        request.getTopP().ifPresent(t -> options.put("top_p", t));
        request.getMaxTokens().ifPresent(m -> options.put("num_predict", m));

        return objectMapper.writeValueAsString(root);
    }

    private ChatResponse handleResponse(HttpResponse<String> response) throws IOException {
        String body = response.body();
        
        if (response.statusCode() != 200) {
            throw handleError(response.statusCode(), body);
        }

        JsonNode json = objectMapper.readTree(body);
        
        String model = json.path("model").asText(null);
        String content = json.path("message").path("content").asText("");
        
        int promptTokens = json.path("prompt_eval_count").asInt(0);
        int completionTokens = json.path("eval_count").asInt(0);
        Usage usage = new Usage(promptTokens, completionTokens);

        String doneReason = json.path("done_reason").asText(null);

        return ChatResponse.builder()
            .provider(Provider.OLLAMA)
            .model(model)
            .content(content)
            .usage(usage)
            .finishReason(doneReason)
            .build();
    }

    private LlmException handleError(int statusCode, String body) {
        String message = "Ollama API error: " + body;
        
        try {
            JsonNode json = objectMapper.readTree(body);
            message = json.path("error").asText(message);
        } catch (Exception e) {
            log.debug("Could not parse error response: {}", body);
        }

        if (statusCode == 404) {
            return new ProviderException("Model not found. Try 'ollama pull <model>' first.", 
                Provider.OLLAMA, statusCode);
        }

        return new ProviderException(message, Provider.OLLAMA, statusCode);
    }

    private static class OllamaStreamIterator implements Iterator<StreamChunk> {
        private final BufferedReader reader;
        private final ObjectMapper objectMapper;
        private StreamChunk next;
        private boolean done;

        OllamaStreamIterator(BufferedReader reader, ObjectMapper objectMapper) {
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
                    
                    JsonNode json = objectMapper.readTree(line);
                    boolean isDone = json.path("done").asBoolean(false);
                    String content = json.path("message").path("content").asText("");

                    if (isDone) {
                        done = true;
                        String doneReason = json.path("done_reason").asText("stop");
                        next = StreamChunk.done(doneReason);
                        return;
                    }

                    if (!content.isEmpty()) {
                        next = StreamChunk.content(content);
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
