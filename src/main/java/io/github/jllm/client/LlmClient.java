package io.github.jllm.client;

import io.github.jllm.model.ChatRequest;
import io.github.jllm.model.ChatResponse;
import io.github.jllm.model.StreamChunk;
import io.github.jllm.provider.Provider;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.Stream;

public interface LlmClient extends AutoCloseable {

    Provider getProvider();

    ChatResponse chat(ChatRequest request);

    CompletableFuture<ChatResponse> chatAsync(ChatRequest request);

    Stream<StreamChunk> chatStream(ChatRequest request);

    void chatStream(ChatRequest request, Consumer<StreamChunk> consumer);

    @Override
    void close();
}
