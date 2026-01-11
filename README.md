# JLlm

Unified Java client for OpenAI, Anthropic, and Ollama.

## Installation

```xml
<dependency>
    <groupId>io.github.jllm</groupId>
    <artifactId>jllm</artifactId>
    <version>1.0.0</version>
</dependency>
```

## Usage

```java
JLlm llm = JLlm.openai(System.getenv("OPENAI_API_KEY"));
ChatResponse response = llm.chat("What is the capital of France?");
System.out.println(response.getContent());
```

### Multiple providers

```java
JLlm llm = JLlm.builder()
    .openai(System.getenv("OPENAI_API_KEY"))
    .anthropic(System.getenv("ANTHROPIC_API_KEY"))
    .ollama()
    .build();

llm.chat(Model.GPT_4O, "Hello!");
llm.chat(Model.CLAUDE_3_5_SONNET, "Hello!");
llm.chat(Model.LLAMA3_2, "Hello!");
```

### Request builder

```java
ChatRequest request = ChatRequest.builder()
    .model(Model.GPT_4O)
    .system("You are a helpful coding assistant")
    .user("How do I read a file in Java?")
    .temperature(0.7)
    .maxTokens(1000)
    .build();

ChatResponse response = llm.chat(request);
```

### Streaming

```java
try (Stream<StreamChunk> stream = llm.chatStream(Model.GPT_4O, "Tell me a story")) {
    stream.forEach(chunk -> System.out.print(chunk.getContent()));
}
```

### Async

```java
CompletableFuture<ChatResponse> future = llm.chatAsync("What is 2+2?");
ChatResponse response = future.join();
```

## Models

```java
// OpenAI
Model.GPT_4O
Model.GPT_4O_MINI
Model.GPT_4_TURBO
Model.O1
Model.O3_MINI

// Anthropic
Model.CLAUDE_3_5_SONNET
Model.CLAUDE_3_5_HAIKU
Model.CLAUDE_3_OPUS
Model.CLAUDE_SONNET_4

// Ollama
Model.LLAMA3_2
Model.MISTRAL
Model.MIXTRAL
Model.CODELLAMA
Model.DEEPSEEK_R1

// Custom
Model.openai("gpt-4-custom")
Model.ollama("my-local-model")
```

## Retry configuration

```java
JLlm llm = JLlm.builder()
    .openai(apiKey)
    .retry(RetryConfig.builder()
        .maxRetries(5)
        .initialDelay(Duration.ofMillis(500))
        .maxDelay(Duration.ofSeconds(30))
        .multiplier(2.0)
        .build())
    .build();
```

## Error handling

```java
try {
    ChatResponse response = llm.chat("Hello");
} catch (AuthenticationException e) {
    System.err.println("Invalid API key");
} catch (RateLimitException e) {
    System.err.println("Rate limited, retry after: " + e.getRetryAfter());
} catch (ProviderException e) {
    System.err.println("Provider error: " + e.getStatusCode());
} catch (LlmException e) {
    System.err.println("Error: " + e.getMessage());
}
```

## Requirements

- Java 17+
- Ollama running locally (for Ollama models)

## License

MIT
