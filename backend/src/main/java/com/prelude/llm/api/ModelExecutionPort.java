package com.prelude.llm.api;

import java.util.List;

/**
 * Executes model calls against immutable snapshots. Mutable profiles only affect
 * the next snapshot, never a running one.
 */
public interface ModelExecutionPort {

    ModelExecutionSnapshotRef freezeSnapshot(FreezeSnapshotCommand command);

    FrozenModelConfiguration frozenConfiguration(Long accountId, Long snapshotId);

    CompletionResult complete(ModelExecutionRequest request);

    void stream(ModelExecutionRequest request, StreamSink sink);

    record FreezeSnapshotCommand(
        Long accountId,
        String reasoningLevel,
        String requestedModel
    ) {
    }

    record FrozenModelConfiguration(String model, String reasoningLevel, String capabilityVersion) {
    }

    record ModelExecutionRequest(
        Long snapshotId,
        String purpose,
        String promptId,
        ResponseMode responseMode,
        List<Message> messages,
        List<Attachment> attachments,
        List<ToolBinding> tools
    ) {
    }

    enum ResponseMode {
        PLAIN_TEXT,
        JSON_OBJECT,
        JSON_ARRAY
    }

    record ToolBinding(
        String name,
        String description,
        String inputSchema,
        ToolHandler handler
    ) {
    }

    @FunctionalInterface
    interface ToolHandler {
        String call(String argumentsJson);
    }

    record Message(String role, String content) {
    }

    /**
     * Caller-supplied image bytes for multimodal model requests. The caller owns reading and
     * validating the bytes before constructing the attachment.
     */
    record Attachment(String fileName, String mediaType, byte[] content) {
    }

    interface StreamSink {

        void onNext(String delta);
    }

    record CompletionResult(String content, Usage usage) {
    }

    /**
     * Usage handoff for telemetry: correlation and token accounting.
     * Values come only from provider responses.
     */
    record Usage(
        Long snapshotId,
        String purpose,
        String provider,
        String model,
        Long inputTokens,
        Long outputTokens,
        Long totalTokens
    ) {
    }
}
