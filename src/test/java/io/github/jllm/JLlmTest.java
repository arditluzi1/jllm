package io.github.jllm;

import io.github.jllm.exception.LlmException;
import io.github.jllm.model.ChatRequest;
import io.github.jllm.model.Message;
import io.github.jllm.model.Model;
import io.github.jllm.provider.Provider;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class JLlmTest {

    @Test
    void builder_createsInstanceWithMultipleProviders() {
        JLlm llm = JLlm.builder()
            .openai("test-openai-key")
            .anthropic("test-anthropic-key")
            .ollama()
            .defaultModel(Model.GPT_4O)
            .build();

        assertThat(llm.hasProvider(Provider.OPENAI)).isTrue();
        assertThat(llm.hasProvider(Provider.ANTHROPIC)).isTrue();
        assertThat(llm.hasProvider(Provider.OLLAMA)).isTrue();
        assertThat(llm.getDefaultModel()).isEqualTo(Model.GPT_4O);

        llm.close();
    }

    @Test
    void openai_createsOpenAiOnlyInstance() {
        JLlm llm = JLlm.openai("test-key");

        assertThat(llm.hasProvider(Provider.OPENAI)).isTrue();
        assertThat(llm.hasProvider(Provider.ANTHROPIC)).isFalse();
        assertThat(llm.getDefaultModel()).isEqualTo(Model.GPT_4O);

        llm.close();
    }

    @Test
    void anthropic_createsAnthropicOnlyInstance() {
        JLlm llm = JLlm.anthropic("test-key");

        assertThat(llm.hasProvider(Provider.ANTHROPIC)).isTrue();
        assertThat(llm.hasProvider(Provider.OPENAI)).isFalse();
        assertThat(llm.getDefaultModel()).isEqualTo(Model.CLAUDE_3_5_SONNET);

        llm.close();
    }

    @Test
    void ollama_createsOllamaOnlyInstance() {
        JLlm llm = JLlm.ollama();

        assertThat(llm.hasProvider(Provider.OLLAMA)).isTrue();
        assertThat(llm.hasProvider(Provider.OPENAI)).isFalse();
        assertThat(llm.getDefaultModel()).isEqualTo(Model.LLAMA3_2);

        llm.close();
    }

    @Test
    void chat_withUnconfiguredProvider_throwsException() {
        JLlm llm = JLlm.openai("test-key");

        assertThatThrownBy(() -> llm.chat(Model.CLAUDE_3_5_SONNET, "Hello"))
            .isInstanceOf(LlmException.class)
            .hasMessageContaining("ANTHROPIC is not configured");

        llm.close();
    }

    @Test
    void chatRequest_buildsCorrectly() {
        ChatRequest request = ChatRequest.builder()
            .model(Model.GPT_4O)
            .system("You are a helpful assistant")
            .user("Hello!")
            .temperature(0.7)
            .maxTokens(100)
            .build();

        assertThat(request.getModel()).isEqualTo(Model.GPT_4O);
        assertThat(request.getMessages()).hasSize(2);
        assertThat(request.getTemperature()).contains(0.7);
        assertThat(request.getMaxTokens()).contains(100);
    }

    @Test
    void chatRequest_withoutModel_throwsException() {
        assertThatThrownBy(() -> ChatRequest.builder()
            .user("Hello")
            .build())
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("model");
    }

    @Test
    void chatRequest_withoutMessages_throwsException() {
        assertThatThrownBy(() -> ChatRequest.builder()
            .model(Model.GPT_4O)
            .build())
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("messages must not be empty");
    }

    @Test
    void message_factoryMethods_createCorrectRoles() {
        Message system = Message.system("System prompt");
        Message user = Message.user("User message");
        Message assistant = Message.assistant("Response");

        assertThat(system.getRole().getValue()).isEqualTo("system");
        assertThat(user.getRole().getValue()).isEqualTo("user");
        assertThat(assistant.getRole().getValue()).isEqualTo("assistant");
    }

    @Test
    void model_predefinedModels_haveCorrectProviders() {
        assertThat(Model.GPT_4O.getProvider()).isEqualTo(Provider.OPENAI);
        assertThat(Model.GPT_4O_MINI.getProvider()).isEqualTo(Provider.OPENAI);
        assertThat(Model.CLAUDE_3_5_SONNET.getProvider()).isEqualTo(Provider.ANTHROPIC);
        assertThat(Model.CLAUDE_3_OPUS.getProvider()).isEqualTo(Provider.ANTHROPIC);
        assertThat(Model.LLAMA3_2.getProvider()).isEqualTo(Provider.OLLAMA);
        assertThat(Model.MISTRAL.getProvider()).isEqualTo(Provider.OLLAMA);
    }

    @Test
    void model_custom_createsWithCorrectProvider() {
        Model customOpenAi = Model.openai("gpt-5");
        Model customAnthropic = Model.anthropic("claude-4");
        Model customOllama = Model.ollama("my-model");

        assertThat(customOpenAi.getProvider()).isEqualTo(Provider.OPENAI);
        assertThat(customOpenAi.getModelId()).isEqualTo("gpt-5");
        assertThat(customAnthropic.getProvider()).isEqualTo(Provider.ANTHROPIC);
        assertThat(customOllama.getProvider()).isEqualTo(Provider.OLLAMA);
    }
}
