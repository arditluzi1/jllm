package io.github.jllm.provider;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import io.github.jllm.config.ProviderConfig;
import io.github.jllm.config.RetryConfig;
import io.github.jllm.exception.AuthenticationException;
import io.github.jllm.exception.RateLimitException;
import io.github.jllm.model.ChatRequest;
import io.github.jllm.model.ChatResponse;
import io.github.jllm.model.Model;
import io.github.jllm.provider.openai.OpenAiClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.*;

class OpenAiClientTest {

    private WireMockServer wireMock;
    private OpenAiClient client;

    @BeforeEach
    void setUp() {
        wireMock = new WireMockServer(wireMockConfig().dynamicPort());
        wireMock.start();
        WireMock.configureFor("localhost", wireMock.port());

        ProviderConfig config = ProviderConfig.openai("test-api-key")
            .baseUrl("http://localhost:" + wireMock.port() + "/v1")
            .build();

        client = new OpenAiClient(config, RetryConfig.NONE);
    }

    @AfterEach
    void tearDown() {
        client.close();
        wireMock.stop();
    }

    @Test
    void chat_returnsSuccessfulResponse() {
        stubFor(post(urlEqualTo("/v1/chat/completions"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                        "id": "chatcmpl-123",
                        "object": "chat.completion",
                        "created": 1677652288,
                        "model": "gpt-4o",
                        "choices": [{
                            "index": 0,
                            "message": {
                                "role": "assistant",
                                "content": "Hello! How can I help you today?"
                            },
                            "finish_reason": "stop"
                        }],
                        "usage": {
                            "prompt_tokens": 9,
                            "completion_tokens": 12,
                            "total_tokens": 21
                        }
                    }
                    """)));

        ChatRequest request = ChatRequest.model(Model.GPT_4O)
            .user("Hello!")
            .build();

        ChatResponse response = client.chat(request);

        assertThat(response.getContent()).isEqualTo("Hello! How can I help you today?");
        assertThat(response.getId()).contains("chatcmpl-123");
        assertThat(response.getModel()).contains("gpt-4o");
        assertThat(response.getFinishReason()).contains("stop");
        assertThat(response.getUsage()).isPresent();
        assertThat(response.getUsage().get().getTotalTokens()).isEqualTo(21);
    }

    @Test
    void chat_withAuthError_throwsAuthenticationException() {
        stubFor(post(urlEqualTo("/v1/chat/completions"))
            .willReturn(aResponse()
                .withStatus(401)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                        "error": {
                            "message": "Incorrect API key provided",
                            "type": "invalid_request_error",
                            "code": "invalid_api_key"
                        }
                    }
                    """)));

        ChatRequest request = ChatRequest.model(Model.GPT_4O)
            .user("Hello!")
            .build();

        assertThatThrownBy(() -> client.chat(request))
            .isInstanceOf(AuthenticationException.class)
            .hasMessageContaining("Incorrect API key");
    }

    @Test
    void chat_withRateLimit_throwsRateLimitException() {
        stubFor(post(urlEqualTo("/v1/chat/completions"))
            .willReturn(aResponse()
                .withStatus(429)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                        "error": {
                            "message": "Rate limit exceeded",
                            "type": "rate_limit_error"
                        }
                    }
                    """)));

        ChatRequest request = ChatRequest.model(Model.GPT_4O)
            .user("Hello!")
            .build();

        assertThatThrownBy(() -> client.chat(request))
            .isInstanceOf(RateLimitException.class)
            .hasMessageContaining("Rate limit");
    }

    @Test
    void chat_sendsCorrectHeaders() {
        stubFor(post(urlEqualTo("/v1/chat/completions"))
            .willReturn(aResponse()
                .withStatus(200)
                .withBody("""
                    {
                        "choices": [{"message": {"content": "Hi"}, "finish_reason": "stop"}],
                        "usage": {"prompt_tokens": 1, "completion_tokens": 1, "total_tokens": 2}
                    }
                    """)));

        client.chat(ChatRequest.model(Model.GPT_4O).user("Hi").build());

        verify(postRequestedFor(urlEqualTo("/v1/chat/completions"))
            .withHeader("Authorization", equalTo("Bearer test-api-key"))
            .withHeader("Content-Type", equalTo("application/json")));
    }

    @Test
    void chat_sendsCorrectRequestBody() {
        stubFor(post(urlEqualTo("/v1/chat/completions"))
            .willReturn(aResponse()
                .withStatus(200)
                .withBody("""
                    {
                        "choices": [{"message": {"content": "Hi"}, "finish_reason": "stop"}],
                        "usage": {"prompt_tokens": 1, "completion_tokens": 1, "total_tokens": 2}
                    }
                    """)));

        ChatRequest request = ChatRequest.model(Model.GPT_4O)
            .system("You are helpful")
            .user("Hello!")
            .temperature(0.7)
            .maxTokens(100)
            .build();

        client.chat(request);

        verify(postRequestedFor(urlEqualTo("/v1/chat/completions"))
            .withRequestBody(matchingJsonPath("$.model", equalTo("gpt-4o")))
            .withRequestBody(matchingJsonPath("$.messages[0].role", equalTo("system")))
            .withRequestBody(matchingJsonPath("$.messages[0].content", equalTo("You are helpful")))
            .withRequestBody(matchingJsonPath("$.messages[1].role", equalTo("user")))
            .withRequestBody(matchingJsonPath("$.messages[1].content", equalTo("Hello!")))
            .withRequestBody(matchingJsonPath("$.temperature", equalTo("0.7")))
            .withRequestBody(matchingJsonPath("$.max_tokens", equalTo("100"))));
    }
}
