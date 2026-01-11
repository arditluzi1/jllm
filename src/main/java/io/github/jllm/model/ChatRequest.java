package io.github.jllm.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class ChatRequest {
    private final Model model;
    private final List<Message> messages;
    private final Double temperature;
    private final Integer maxTokens;
    private final Double topP;
    private final String stopSequence;
    private final boolean stream;

    private ChatRequest(Builder builder) {
        this.model = Objects.requireNonNull(builder.model, "model must not be null");
        this.messages = Collections.unmodifiableList(new ArrayList<>(builder.messages));
        this.temperature = builder.temperature;
        this.maxTokens = builder.maxTokens;
        this.topP = builder.topP;
        this.stopSequence = builder.stopSequence;
        this.stream = builder.stream;

        if (messages.isEmpty()) {
            throw new IllegalArgumentException("messages must not be empty");
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public static Builder model(Model model) {
        return new Builder().model(model);
    }

    public Model getModel() {
        return model;
    }

    public List<Message> getMessages() {
        return messages;
    }

    public Optional<Double> getTemperature() {
        return Optional.ofNullable(temperature);
    }

    public Optional<Integer> getMaxTokens() {
        return Optional.ofNullable(maxTokens);
    }

    public Optional<Double> getTopP() {
        return Optional.ofNullable(topP);
    }

    public Optional<String> getStopSequence() {
        return Optional.ofNullable(stopSequence);
    }

    public boolean isStream() {
        return stream;
    }

    @Override
    public String toString() {
        return "ChatRequest{model=" + model + 
               ", messages=" + messages.size() + 
               ", temperature=" + temperature + 
               ", maxTokens=" + maxTokens + '}';
    }

    public static class Builder {
        private Model model;
        private final List<Message> messages = new ArrayList<>();
        private Double temperature;
        private Integer maxTokens;
        private Double topP;
        private String stopSequence;
        private boolean stream = false;

        public Builder model(Model model) {
            this.model = model;
            return this;
        }

        public Builder messages(List<Message> messages) {
            this.messages.addAll(messages);
            return this;
        }

        public Builder message(Message message) {
            this.messages.add(message);
            return this;
        }

        public Builder system(String content) {
            return message(Message.system(content));
        }

        public Builder user(String content) {
            return message(Message.user(content));
        }

        public Builder assistant(String content) {
            return message(Message.assistant(content));
        }

        public Builder temperature(double temperature) {
            if (temperature < 0 || temperature > 2) {
                throw new IllegalArgumentException("temperature must be between 0 and 2");
            }
            this.temperature = temperature;
            return this;
        }

        public Builder maxTokens(int maxTokens) {
            if (maxTokens < 1) {
                throw new IllegalArgumentException("maxTokens must be at least 1");
            }
            this.maxTokens = maxTokens;
            return this;
        }

        public Builder topP(double topP) {
            if (topP < 0 || topP > 1) {
                throw new IllegalArgumentException("topP must be between 0 and 1");
            }
            this.topP = topP;
            return this;
        }

        public Builder stopSequence(String stopSequence) {
            this.stopSequence = stopSequence;
            return this;
        }

        public Builder stream(boolean stream) {
            this.stream = stream;
            return this;
        }

        public Builder stream() {
            return stream(true);
        }

        public ChatRequest build() {
            return new ChatRequest(this);
        }
    }
}
