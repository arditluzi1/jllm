package io.github.jllm.config;

import io.github.jllm.model.Model;
import io.github.jllm.provider.Provider;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

public class LlmConfig {
    private final Map<Provider, ProviderConfig> providerConfigs;
    private final RetryConfig retryConfig;
    private final Model defaultModel;

    private LlmConfig(Builder builder) {
        this.providerConfigs = Map.copyOf(builder.providerConfigs);
        this.retryConfig = builder.retryConfig != null ? builder.retryConfig : RetryConfig.DEFAULT;
        this.defaultModel = builder.defaultModel;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static LlmConfig openai(String apiKey) {
        return builder()
            .provider(ProviderConfig.openai(apiKey).build())
            .defaultModel(Model.GPT_4O)
            .build();
    }

    public static LlmConfig anthropic(String apiKey) {
        return builder()
            .provider(ProviderConfig.anthropic(apiKey).build())
            .defaultModel(Model.CLAUDE_3_5_SONNET)
            .build();
    }

    public static LlmConfig ollama() {
        return builder()
            .provider(ProviderConfig.ollama().build())
            .defaultModel(Model.LLAMA3_2)
            .build();
    }

    public Optional<ProviderConfig> getProviderConfig(Provider provider) {
        return Optional.ofNullable(providerConfigs.get(provider));
    }

    public Map<Provider, ProviderConfig> getProviderConfigs() {
        return providerConfigs;
    }

    public RetryConfig getRetryConfig() {
        return retryConfig;
    }

    public Optional<Model> getDefaultModel() {
        return Optional.ofNullable(defaultModel);
    }

    public static class Builder {
        private final Map<Provider, ProviderConfig> providerConfigs = new EnumMap<>(Provider.class);
        private RetryConfig retryConfig;
        private Model defaultModel;

        public Builder provider(ProviderConfig config) {
            this.providerConfigs.put(config.getProvider(), config);
            return this;
        }

        public Builder openai(String apiKey) {
            return provider(ProviderConfig.openai(apiKey).build());
        }

        public Builder anthropic(String apiKey) {
            return provider(ProviderConfig.anthropic(apiKey).build());
        }

        public Builder ollama() {
            return provider(ProviderConfig.ollama().build());
        }

        public Builder ollama(String baseUrl) {
            return provider(ProviderConfig.ollama().baseUrl(baseUrl).build());
        }

        public Builder retry(RetryConfig retryConfig) {
            this.retryConfig = retryConfig;
            return this;
        }

        public Builder noRetry() {
            this.retryConfig = RetryConfig.NONE;
            return this;
        }

        public Builder defaultModel(Model model) {
            this.defaultModel = model;
            return this;
        }

        public LlmConfig build() {
            return new LlmConfig(this);
        }
    }
}
