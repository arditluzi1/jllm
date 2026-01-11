package io.github.jllm.config;

import io.github.jllm.provider.Provider;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class ProviderConfig {
    private final Provider provider;
    private final String apiKey;
    private final String baseUrl;
    private final Duration timeout;
    private final Map<String, String> headers;

    private ProviderConfig(Builder builder) {
        this.provider = Objects.requireNonNull(builder.provider, "provider must not be null");
        this.apiKey = builder.apiKey;
        this.baseUrl = builder.baseUrl != null ? builder.baseUrl : provider.getDefaultBaseUrl();
        this.timeout = builder.timeout != null ? builder.timeout : Duration.ofSeconds(60);
        this.headers = Map.copyOf(builder.headers);
    }

    public static Builder builder(Provider provider) {
        return new Builder(provider);
    }

    public static Builder openai(String apiKey) {
        return new Builder(Provider.OPENAI).apiKey(apiKey);
    }

    public static Builder anthropic(String apiKey) {
        return new Builder(Provider.ANTHROPIC).apiKey(apiKey);
    }

    public static Builder ollama() {
        return new Builder(Provider.OLLAMA);
    }

    public Provider getProvider() {
        return provider;
    }

    public Optional<String> getApiKey() {
        return Optional.ofNullable(apiKey);
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public Duration getTimeout() {
        return timeout;
    }

    public Map<String, String> getHeaders() {
        return headers;
    }

    public static class Builder {
        private final Provider provider;
        private String apiKey;
        private String baseUrl;
        private Duration timeout;
        private final Map<String, String> headers = new HashMap<>();

        public Builder(Provider provider) {
            this.provider = provider;
        }

        public Builder apiKey(String apiKey) {
            this.apiKey = apiKey;
            return this;
        }

        public Builder baseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
            return this;
        }

        public Builder timeout(Duration timeout) {
            this.timeout = timeout;
            return this;
        }

        public Builder header(String name, String value) {
            this.headers.put(name, value);
            return this;
        }

        public Builder headers(Map<String, String> headers) {
            this.headers.putAll(headers);
            return this;
        }

        public ProviderConfig build() {
            return new ProviderConfig(this);
        }
    }
}
