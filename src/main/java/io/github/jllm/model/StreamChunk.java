package io.github.jllm.model;

import java.util.Optional;

public class StreamChunk {
    private final String id;
    private final String content;
    private final String finishReason;
    private final boolean done;

    public StreamChunk(String id, String content, String finishReason, boolean done) {
        this.id = id;
        this.content = content;
        this.finishReason = finishReason;
        this.done = done;
    }

    public static StreamChunk content(String content) {
        return new StreamChunk(null, content, null, false);
    }

    public static StreamChunk done(String finishReason) {
        return new StreamChunk(null, "", finishReason, true);
    }

    public Optional<String> getId() {
        return Optional.ofNullable(id);
    }

    public String getContent() {
        return content != null ? content : "";
    }

    public Optional<String> getFinishReason() {
        return Optional.ofNullable(finishReason);
    }

    public boolean isDone() {
        return done;
    }

    @Override
    public String toString() {
        return "StreamChunk{content='" + content + "', done=" + done + '}';
    }
}
