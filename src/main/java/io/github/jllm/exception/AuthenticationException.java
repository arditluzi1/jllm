package io.github.jllm.exception;

import io.github.jllm.provider.Provider;

public class AuthenticationException extends LlmException {

    public AuthenticationException(String message, Provider provider) {
        super(message, provider, 401, "authentication_error");
    }

    public AuthenticationException(Provider provider) {
        super("Authentication failed for " + provider.name() + ". Please check your API key.", 
              provider, 401, "authentication_error");
    }

    @Override
    public boolean isRetryable() {
        return false;
    }
}
