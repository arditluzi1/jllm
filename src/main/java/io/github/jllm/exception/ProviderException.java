package io.github.jllm.exception;

import io.github.jllm.provider.Provider;

public class ProviderException extends LlmException {

    public ProviderException(String message, Provider provider, int statusCode) {
        super(message, provider, statusCode, null);
    }

    public ProviderException(String message, Provider provider, int statusCode, String errorCode) {
        super(message, provider, statusCode, errorCode);
    }

    public ProviderException(String message, Throwable cause, Provider provider, int statusCode) {
        super(message, cause, provider, statusCode, null);
    }
}
