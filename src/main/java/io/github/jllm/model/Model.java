package io.github.jllm.model;

import io.github.jllm.provider.Provider;
import java.util.Objects;

public class Model {
    
    public static final Model GPT_4O = new Model(Provider.OPENAI, "gpt-4o");
    public static final Model GPT_4O_MINI = new Model(Provider.OPENAI, "gpt-4o-mini");
    public static final Model GPT_4_TURBO = new Model(Provider.OPENAI, "gpt-4-turbo");
    public static final Model GPT_4 = new Model(Provider.OPENAI, "gpt-4");
    public static final Model GPT_3_5_TURBO = new Model(Provider.OPENAI, "gpt-3.5-turbo");
    public static final Model O1 = new Model(Provider.OPENAI, "o1");
    public static final Model O1_MINI = new Model(Provider.OPENAI, "o1-mini");
    public static final Model O3_MINI = new Model(Provider.OPENAI, "o3-mini");

    public static final Model CLAUDE_3_5_SONNET = new Model(Provider.ANTHROPIC, "claude-3-5-sonnet-latest");
    public static final Model CLAUDE_3_5_HAIKU = new Model(Provider.ANTHROPIC, "claude-3-5-haiku-latest");
    public static final Model CLAUDE_3_OPUS = new Model(Provider.ANTHROPIC, "claude-3-opus-latest");
    public static final Model CLAUDE_3_SONNET = new Model(Provider.ANTHROPIC, "claude-3-sonnet-20240229");
    public static final Model CLAUDE_3_HAIKU = new Model(Provider.ANTHROPIC, "claude-3-haiku-20240307");
    public static final Model CLAUDE_SONNET_4 = new Model(Provider.ANTHROPIC, "claude-sonnet-4-20250514");
    public static final Model CLAUDE_OPUS_4 = new Model(Provider.ANTHROPIC, "claude-opus-4-20250514");

    public static final Model LLAMA3_2 = new Model(Provider.OLLAMA, "llama3.2");
    public static final Model LLAMA3_1 = new Model(Provider.OLLAMA, "llama3.1");
    public static final Model LLAMA3 = new Model(Provider.OLLAMA, "llama3");
    public static final Model MISTRAL = new Model(Provider.OLLAMA, "mistral");
    public static final Model MIXTRAL = new Model(Provider.OLLAMA, "mixtral");
    public static final Model CODELLAMA = new Model(Provider.OLLAMA, "codellama");
    public static final Model PHI3 = new Model(Provider.OLLAMA, "phi3");
    public static final Model GEMMA2 = new Model(Provider.OLLAMA, "gemma2");
    public static final Model QWEN2_5 = new Model(Provider.OLLAMA, "qwen2.5");
    public static final Model DEEPSEEK_R1 = new Model(Provider.OLLAMA, "deepseek-r1");

    private final Provider provider;
    private final String modelId;

    public Model(Provider provider, String modelId) {
        this.provider = Objects.requireNonNull(provider, "provider must not be null");
        this.modelId = Objects.requireNonNull(modelId, "modelId must not be null");
    }

    public static Model custom(Provider provider, String modelId) {
        return new Model(provider, modelId);
    }

    public static Model openai(String modelId) {
        return new Model(Provider.OPENAI, modelId);
    }

    public static Model anthropic(String modelId) {
        return new Model(Provider.ANTHROPIC, modelId);
    }

    public static Model ollama(String modelId) {
        return new Model(Provider.OLLAMA, modelId);
    }

    public Provider getProvider() {
        return provider;
    }

    public String getModelId() {
        return modelId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Model model = (Model) o;
        return provider == model.provider && Objects.equals(modelId, model.modelId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(provider, modelId);
    }

    @Override
    public String toString() {
        return provider.name().toLowerCase() + ":" + modelId;
    }
}
