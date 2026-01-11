package io.github.jllm.provider;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import io.github.jllm.config.ProviderConfig;
import io.github.jllm.config.RetryConfig;
import io.github.jllm.exception.AuthenticationException;
import io.github.jllm.model.ChatRequest;
import io.github.jllm.model.ChatResponse;
import io.github.jllm.model.Model;
import io.github.jllm.provider.anthropic.AnthropicClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.*;

class AnthropicClientTest {

    private WireMockServer wireMock;
    private AnthropicClient client;

    @BeforeEach
    void setUp() {
        wireMock = new WireMockServer(wireMockConfig().dynamicPort());
        wireMock.start();
        WireMock.configureFor("localhost", wireMock.port());

        ProviderConfig config = ProviderConfig.anthropic("test-api-key")
            .baseUrl("http://localhost:" + wireMock.port() + "/v1")
            .build();

        client = new AnthropicClient(config, RetryConfig.NONE);
    }

    @AfterEach
    void tearDown() {
        client.close();
        wireMock.stop();
    }

    @Test
    void chat_returnsSuccessfulResponse() {
        stubFor(post(urlEqualTo("/v1/messages"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                        "id": "msg_123",
                        "type": "message",
                        "role": "assistant",
                        "model": "claude-3-5-sonnet-latest",
                        "content": [{
                            "type": "text",
                            "text": "Hello! I'm Claude, an AI assistant."
                        }],
                        "stop_reason": "end_turn",
                        "usage": {
                            "input_tokens": 10,
                            "output_tokens": 15
                        }
                    }
                    """)));

        ChatRequest request = ChatRequest.model(Model.CLAUDE_3_5_SONNET)
            .user("Hello!")
            .build();

        ChatResponse response = client.chat(request);

        assertThat(response.getContent()).isEqualTo("Hello! I'm Claude, an AI assistant.");
        assertThat(response.getId()).contains("msg_123");
        assertThat(response.getModel()).contains("claude-3-5-sonnet-latest");
        assertThat(response.getFinishReason()).contains("end_turn");
        assertThat(response.getUsage()).isPresent();
        assertThat(response.getUsage().get().getTotalTokens()).isEqualTo(25);
    }

    @Test
    void chat_sendsCorrectHeaders() {
        stubFor(post(urlEqualTo("/v1/messages"))
            .willReturn(aResponse()
                .withStatus(200)
                .withBody("""
                    {
                        "content": [{"type": "text", "text": "Hi"}],
                        "stop_reason": "end_turn",
                        "usage": {"input_tokens": 1, "output_tokens": 1}
                    }
                    """)));

        client.chat(ChatRequest.model(Model.CLAUDE_3_5_SONNET).user("Hi").build());

        verify(postRequestedFor(urlEqualTo("/v1/messages"))
            .withHeader("x-api-key", equalTo("test-api-key"))
            .withHeader("anthropic-version", equalTo("2023-06-01"))
            .withHeader("Content-Type", equalTo("application/json")));
    }

    @Test
    void chat_handlesSystemMessageCorrectly() {
        stubFor(post(urlEqualTo("/v1/messages"))
            .willReturn(aResponse()
                .withStatus(200)
                .withBody("""
                    {
                        "content": [{"type": "text", "text": "Response"}],
                        "stop_reason": "end_turn",
                        "usage": {"input_tokens": 1, "output_tokens": 1}
                    }
                    """)));

        ChatRequest request = ChatRequest.model(Model.CLAUDE_3_5_SONNET)
            .system("You are a helpful assistant")
            .user("Hello!")
            .build();

        client.chat(request);

        verify(postRequestedFor(urlEqualTo("/v1/messages"))
            .withRequestBody(matchingJsonPath("$.system", equalTo("You are a helpful assistant")))
            .withRequestBody(matchingJsonPath("$.messages[0].role", equalTo("user")))
            .withRequestBody(matchingJsonPath("$.messages[0].content", equalTo("Hello!"))));
    }

    @Test
    void chat_withAuthError_throwsAuthenticationException() {
        stubFor(post(urlEqualTo("/v1/messages"))
            .willReturn(aResponse()
                .withStatus(401)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                        "type": "error",
                        "error": {
                            "type": "authentication_error",
                            "message": "Invalid API key"
                        }
                    }
                    """)));

        ChatRequest request = ChatRequest.model(Model.CLAUDE_3_5_SONNET)
            .user("Hello!")
            .build();

        assertThatThrownBy(() -> client.chat(request))
            .isInstanceOf(AuthenticationException.class)
            .hasMessageContaining("Invalid API key");
    }

    @Test
    void chat_sendsMaxTokens() {
        stubFor(post(urlEqualTo("/v1/messages"))
            .willReturn(aResponse()
                .withStatus(200)
                .withBody("""
                    {
                        "content": [{"type": "text", "text": "Response"}],
                        "stop_reason": "end_turn",
                        "usage": {"input_tokens": 1, "output_tokens": 1}
                    }
                    """)));

        ChatRequest request = ChatRequest.model(Model.CLAUDE_3_5_SONNET)
            .user("Hello!")
            .maxTokens(500)
            .build();

        client.chat(request);

        verify(postRequestedFor(urlEqualTo("/v1/messages"))
            .withRequestBody(matchingJsonPath("$.max_tokens", equalTo("500"))));
    }
}
