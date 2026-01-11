package io.github.jllm.exception;

import io.github.jllm.provider.Provider;
import java.util.Optional;

public class LlmException extends RuntimeException {
    private final Provider provider;
    private final Integer statusCode;
    private final String errorCode;

    public LlmException(String message) {
        super(message);
        this.provider = null;
        this.statusCode = null;
        this.errorCode = null;
    }

    public LlmException(String message, Throwable cause) {
        super(message, cause);
        this.provider = null;
        this.statusCode = null;
        this.errorCode = null;
    }

    public LlmException(String message, Provider provider, Integer statusCode, String errorCode) {
        super(message);
        this.provider = provider;
        this.statusCode = statusCode;
        this.errorCode = errorCode;
    }

    public LlmException(String message, Throwable cause, Provider provider, Integer statusCode, String errorCode) {
        super(message, cause);
        this.provider = provider;
        this.statusCode = statusCode;
        this.errorCode = errorCode;
    }

    public Optional<Provider> getProvider() {
        return Optional.ofNullable(provider);
    }

    public Optional<Integer> getStatusCode() {
        return Optional.ofNullable(statusCode);
    }

    public Optional<String> getErrorCode() {
        return Optional.ofNullable(errorCode);
    }

    public boolean isRetryable() {
        if (statusCode == null) return false;
        return statusCode == 429 || statusCode >= 500;
    }
}
