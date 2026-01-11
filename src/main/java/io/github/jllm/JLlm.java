package io.github.jllm;

import io.github.jllm.client.LlmClient;
import io.github.jllm.config.LlmConfig;
import io.github.jllm.config.ProviderConfig;
import io.github.jllm.config.RetryConfig;
import io.github.jllm.exception.LlmException;
import io.github.jllm.model.*;
import io.github.jllm.provider.Provider;
import io.github.jllm.provider.anthropic.AnthropicClient;
import io.github.jllm.provider.ollama.OllamaClient;
import io.github.jllm.provider.openai.OpenAiClient;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.Stream;

public final class JLlm implements AutoCloseable {
    private final LlmConfig config;
    private final Map<Provider, LlmClient> clients;
    private final Model defaultModel;

    private JLlm(LlmConfig config) {
        this.config = config;
        this.clients = new EnumMap<>(Provider.class);
        this.defaultModel = config.getDefaultModel().orElse(null);
        initializeClients();
    }

    private void initializeClients() {
        RetryConfig retryConfig = config.getRetryConfig();
        
        for (Map.Entry<Provider, ProviderConfig> entry : config.getProviderConfigs().entrySet()) {
            Provider provider = entry.getKey();
            ProviderConfig providerConfig = entry.getValue();
            
            LlmClient client = switch (provider) {
                case OPENAI -> new OpenAiClient(providerConfig, retryConfig);
                case ANTHROPIC -> new AnthropicClient(providerConfig, retryConfig);
                case OLLAMA -> new OllamaClient(providerConfig, retryConfig);
            };
            
            clients.put(provider, client);
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public static JLlm openai(String apiKey) {
        return new JLlm(LlmConfig.openai(apiKey));
    }

    public static JLlm anthropic(String apiKey) {
        return new JLlm(LlmConfig.anthropic(apiKey));
    }

    public static JLlm ollama() {
        return new JLlm(LlmConfig.ollama());
    }

    public static JLlm fromEnvironment() {
        Builder builder = builder();
        
        String openaiKey = System.getenv("OPENAI_API_KEY");
        if (openaiKey != null && !openaiKey.isBlank()) {
            builder.openai(openaiKey);
        }
        
        String anthropicKey = System.getenv("ANTHROPIC_API_KEY");
        if (anthropicKey != null && !anthropicKey.isBlank()) {
            builder.anthropic(anthropicKey);
        }

        builder.ollama();
        
        return builder.build();
    }

    public ChatResponse chat(String message) {
        if (defaultModel == null) {
            throw new LlmException("No default model configured. Use chat(Model, String) instead.");
        }
        return chat(defaultModel, message);
    }

    public ChatResponse chat(Model model, String message) {
        return chat(ChatRequest.model(model)
            .user(message)
            .build());
    }

    public ChatResponse chat(String systemPrompt, String message) {
        if (defaultModel == null) {
            throw new LlmException("No default model configured. Use chat(Model, String, String) instead.");
        }
        return chat(defaultModel, systemPrompt, message);
    }

    public ChatResponse chat(Model model, String systemPrompt, String message) {
        return chat(ChatRequest.model(model)
            .system(systemPrompt)
            .user(message)
            .build());
    }

    public ChatResponse chat(ChatRequest request) {
        LlmClient client = getClientForModel(request.getModel());
        return client.chat(request);
    }

    public CompletableFuture<ChatResponse> chatAsync(ChatRequest request) {
        LlmClient client = getClientForModel(request.getModel());
        return client.chatAsync(request);
    }

    public CompletableFuture<ChatResponse> chatAsync(String message) {
        if (defaultModel == null) {
            throw new LlmException("No default model configured.");
        }
        return chatAsync(ChatRequest.model(defaultModel).user(message).build());
    }

    public Stream<StreamChunk> chatStream(ChatRequest request) {
        LlmClient client = getClientForModel(request.getModel());
        return client.chatStream(request);
    }

    public Stream<StreamChunk> chatStream(String message) {
        if (defaultModel == null) {
            throw new LlmException("No default model configured.");
        }
        return chatStream(ChatRequest.model(defaultModel).user(message).stream().build());
    }

    public Stream<StreamChunk> chatStream(Model model, String message) {
        return chatStream(ChatRequest.model(model).user(message).stream().build());
    }

    public void chatStream(ChatRequest request, Consumer<StreamChunk> consumer) {
        LlmClient client = getClientForModel(request.getModel());
        client.chatStream(request, consumer);
    }

    public String chatStreamAndCollect(Model model, String message) {
        StringBuilder result = new StringBuilder();
        try (Stream<StreamChunk> stream = chatStream(model, message)) {
            stream.forEach(chunk -> result.append(chunk.getContent()));
        }
        return result.toString();
    }

    public LlmClient getClient(Provider provider) {
        LlmClient client = clients.get(provider);
        if (client == null) {
            throw new LlmException("Provider " + provider + " is not configured");
        }
        return client;
    }

    private LlmClient getClientForModel(Model model) {
        Provider provider = model.getProvider();
        LlmClient client = clients.get(provider);
        if (client == null) {
            throw new LlmException("Provider " + provider + " is not configured. " +
                "Add it using JLlm.builder()." + provider.name().toLowerCase() + "(apiKey)");
        }
        return client;
    }

    public Model getDefaultModel() {
        return defaultModel;
    }

    public boolean hasProvider(Provider provider) {
        return clients.containsKey(provider);
    }

    @Override
    public void close() {
        for (LlmClient client : clients.values()) {
            try {
                client.close();
            } catch (Exception e) {
            }
        }
        clients.clear();
    }

    public static class Builder {
        private final LlmConfig.Builder configBuilder = LlmConfig.builder();

        public Builder openai(String apiKey) {
            configBuilder.openai(apiKey);
            return this;
        }

        public Builder anthropic(String apiKey) {
            configBuilder.anthropic(apiKey);
            return this;
        }

        public Builder ollama() {
            configBuilder.ollama();
            return this;
        }

        public Builder ollama(String baseUrl) {
            configBuilder.ollama(baseUrl);
            return this;
        }

        public Builder provider(ProviderConfig config) {
            configBuilder.provider(config);
            return this;
        }

        public Builder retry(RetryConfig config) {
            configBuilder.retry(config);
            return this;
        }

        public Builder noRetry() {
            configBuilder.noRetry();
            return this;
        }

        public Builder defaultModel(Model model) {
            configBuilder.defaultModel(model);
            return this;
        }

        public JLlm build() {
            return new JLlm(configBuilder.build());
        }
    }
}
