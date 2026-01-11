package io.github.jllm.model;

import io.github.jllm.provider.Provider;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public class ChatResponse {
    private final String id;
    private final Provider provider;
    private final String model;
    private final String content;
    private final Message message;
    private final Usage usage;
    private final String finishReason;
    private final Instant createdAt;

    private ChatResponse(Builder builder) {
        this.id = builder.id;
        this.provider = builder.provider;
        this.model = builder.model;
        this.content = Objects.requireNonNull(builder.content, "content must not be null");
        this.message = Message.assistant(builder.content);
        this.usage = builder.usage;
        this.finishReason = builder.finishReason;
        this.createdAt = builder.createdAt != null ? builder.createdAt : Instant.now();
    }

    public static Builder builder() {
        return new Builder();
    }

    public Optional<String> getId() {
        return Optional.ofNullable(id);
    }

    public Optional<Provider> getProvider() {
        return Optional.ofNullable(provider);
    }

    public Optional<String> getModel() {
        return Optional.ofNullable(model);
    }

    public String getContent() {
        return content;
    }

    public Message getMessage() {
        return message;
    }

    public Optional<Usage> getUsage() {
        return Optional.ofNullable(usage);
    }

    public Optional<String> getFinishReason() {
        return Optional.ofNullable(finishReason);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public String toString() {
        return "ChatResponse{" +
               "id='" + id + '\'' +
               ", model='" + model + '\'' +
               ", content='" + truncate(content, 50) + '\'' +
               ", usage=" + usage +
               '}';
    }

    private String truncate(String str, int maxLength) {
        if (str == null || str.length() <= maxLength) return str;
        return str.substring(0, maxLength) + "...";
    }

    public static class Builder {
        private String id;
        private Provider provider;
        private String model;
        private String content;
        private Usage usage;
        private String finishReason;
        private Instant createdAt;

        public Builder id(String id) {
            this.id = id;
            return this;
        }

        public Builder provider(Provider provider) {
            this.provider = provider;
            return this;
        }

        public Builder model(String model) {
            this.model = model;
            return this;
        }

        public Builder content(String content) {
            this.content = content;
            return this;
        }

        public Builder usage(Usage usage) {
            this.usage = usage;
            return this;
        }

        public Builder usage(int promptTokens, int completionTokens) {
            this.usage = new Usage(promptTokens, completionTokens);
            return this;
        }

        public Builder finishReason(String finishReason) {
            this.finishReason = finishReason;
            return this;
        }

        public Builder createdAt(Instant createdAt) {
            this.createdAt = createdAt;
            return this;
        }

        public ChatResponse build() {
            return new ChatResponse(this);
        }
    }
}
