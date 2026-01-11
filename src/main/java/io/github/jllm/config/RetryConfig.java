package io.github.jllm.config;

import java.time.Duration;

public class RetryConfig {
    public static final RetryConfig DEFAULT = new RetryConfig(3, Duration.ofMillis(500), Duration.ofSeconds(30), 2.0);
    public static final RetryConfig NONE = new RetryConfig(0, Duration.ZERO, Duration.ZERO, 1.0);

    private final int maxRetries;
    private final Duration initialDelay;
    private final Duration maxDelay;
    private final double multiplier;

    public RetryConfig(int maxRetries, Duration initialDelay, Duration maxDelay, double multiplier) {
        if (maxRetries < 0) {
            throw new IllegalArgumentException("maxRetries must be non-negative");
        }
        if (multiplier < 1.0) {
            throw new IllegalArgumentException("multiplier must be at least 1.0");
        }
        this.maxRetries = maxRetries;
        this.initialDelay = initialDelay;
        this.maxDelay = maxDelay;
        this.multiplier = multiplier;
    }

    public static Builder builder() {
        return new Builder();
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public Duration getInitialDelay() {
        return initialDelay;
    }

    public Duration getMaxDelay() {
        return maxDelay;
    }

    public double getMultiplier() {
        return multiplier;
    }

    public Duration getDelayForAttempt(int attempt) {
        if (attempt <= 0) return initialDelay;
        
        double delay = initialDelay.toMillis() * Math.pow(multiplier, attempt);
        long delayMs = Math.min((long) delay, maxDelay.toMillis());
        return Duration.ofMillis(delayMs);
    }

    public static class Builder {
        private int maxRetries = 3;
        private Duration initialDelay = Duration.ofMillis(500);
        private Duration maxDelay = Duration.ofSeconds(30);
        private double multiplier = 2.0;

        public Builder maxRetries(int maxRetries) {
            this.maxRetries = maxRetries;
            return this;
        }

        public Builder initialDelay(Duration initialDelay) {
            this.initialDelay = initialDelay;
            return this;
        }

        public Builder maxDelay(Duration maxDelay) {
            this.maxDelay = maxDelay;
            return this;
        }

        public Builder multiplier(double multiplier) {
            this.multiplier = multiplier;
            return this;
        }

        public RetryConfig build() {
            return new RetryConfig(maxRetries, initialDelay, maxDelay, multiplier);
        }
    }
}
