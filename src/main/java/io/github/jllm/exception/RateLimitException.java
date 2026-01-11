package io.github.jllm.exception;

import io.github.jllm.provider.Provider;
import java.time.Duration;
import java.util.Optional;

public class RateLimitException extends LlmException {
    private final Duration retryAfter;

    public RateLimitException(String message, Provider provider) {
        super(message, provider, 429, "rate_limit_exceeded");
        this.retryAfter = null;
    }

    public RateLimitException(String message, Provider provider, Duration retryAfter) {
        super(message, provider, 429, "rate_limit_exceeded");
        this.retryAfter = retryAfter;
    }

    public Optional<Duration> getRetryAfter() {
        return Optional.ofNullable(retryAfter);
    }

    @Override
    public boolean isRetryable() {
        return true;
    }
}
