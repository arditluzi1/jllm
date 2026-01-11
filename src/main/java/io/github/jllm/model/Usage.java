package io.github.jllm.model;

public class Usage {
    private final int promptTokens;
    private final int completionTokens;
    private final int totalTokens;

    public Usage(int promptTokens, int completionTokens) {
        this.promptTokens = promptTokens;
        this.completionTokens = completionTokens;
        this.totalTokens = promptTokens + completionTokens;
    }

    public Usage(int promptTokens, int completionTokens, int totalTokens) {
        this.promptTokens = promptTokens;
        this.completionTokens = completionTokens;
        this.totalTokens = totalTokens;
    }

    public int getPromptTokens() {
        return promptTokens;
    }

    public int getCompletionTokens() {
        return completionTokens;
    }

    public int getTotalTokens() {
        return totalTokens;
    }

    @Override
    public String toString() {
        return "Usage{promptTokens=" + promptTokens + 
               ", completionTokens=" + completionTokens + 
               ", totalTokens=" + totalTokens + '}';
    }
}
