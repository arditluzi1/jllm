package io.github.jllm.client;

import io.github.jllm.config.ProviderConfig;
import io.github.jllm.config.RetryConfig;
import io.github.jllm.exception.LlmException;
import io.github.jllm.model.ChatRequest;
import io.github.jllm.model.ChatResponse;
import io.github.jllm.model.StreamChunk;
import io.github.jllm.provider.Provider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.stream.Stream;

public abstract class AbstractLlmClient implements LlmClient {
    protected final Logger log = LoggerFactory.getLogger(getClass());
    
    protected final ProviderConfig config;
    protected final RetryConfig retryConfig;
    protected final HttpClient httpClient;
    protected final ExecutorService executor;

    protected AbstractLlmClient(ProviderConfig config, RetryConfig retryConfig) {
        this.config = config;
        this.retryConfig = retryConfig;
        this.executor = Executors.newVirtualThreadPerTaskExecutor();
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .executor(executor)
            .build();
    }

    @Override
    public Provider getProvider() {
        return config.getProvider();
    }

    @Override
    public CompletableFuture<ChatResponse> chatAsync(ChatRequest request) {
        return CompletableFuture.supplyAsync(() -> chat(request), executor);
    }

    @Override
    public void chatStream(ChatRequest request, Consumer<StreamChunk> consumer) {
        try (Stream<StreamChunk> stream = chatStream(request)) {
            stream.forEach(consumer);
        }
    }

    protected <T> T executeWithRetry(RequestSupplier<T> supplier) {
        int attempts = 0;
        LlmException lastException = null;

        while (attempts <= retryConfig.getMaxRetries()) {
            try {
                return supplier.get();
            } catch (LlmException e) {
                lastException = e;
                if (!e.isRetryable() || attempts >= retryConfig.getMaxRetries()) {
                    throw e;
                }
                
                Duration delay = retryConfig.getDelayForAttempt(attempts);
                log.warn("Request failed (attempt {}), retrying in {}ms: {}", 
                    attempts + 1, delay.toMillis(), e.getMessage());
                
                try {
                    Thread.sleep(addJitter(delay.toMillis()));
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new LlmException("Interrupted during retry delay", ie);
                }
                attempts++;
            }
        }
        
        throw lastException != null ? lastException : new LlmException("Request failed after retries");
    }

    private long addJitter(long delayMs) {
        return delayMs + (long) (Math.random() * delayMs * 0.1);
    }

    @Override
    public void close() {
        executor.shutdown();
    }

    @FunctionalInterface
    protected interface RequestSupplier<T> {
        T get() throws LlmException;
    }
}
