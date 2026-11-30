package com.prelude.llm.api;

/**
 * Normalizes optional surrounding Markdown fences for structured JSON readers.
 * Fence-less responses are returned trimmed and otherwise unchanged.
 */
public final class LlmResponseText {

    /**
     * Strips a surrounding code fence and leaves the JSON body. A fence-less response is
     * returned trimmed and otherwise unchanged.
     */
    public static String stripJsonFence(String content) {
        String trimmed = content.trim();
        if (trimmed.startsWith("```json")) {
            trimmed = trimmed.substring(7);
        } else if (trimmed.startsWith("```")) {
            trimmed = trimmed.substring(3);
        }
        if (trimmed.endsWith("```")) {
            trimmed = trimmed.substring(0, trimmed.length() - 3);
        }
        return trimmed.trim();
    }

    private LlmResponseText() {
    }
}
