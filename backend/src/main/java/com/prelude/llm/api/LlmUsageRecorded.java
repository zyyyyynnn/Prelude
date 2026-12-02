package com.prelude.llm.api;

import java.math.BigDecimal;
import java.time.Instant;

public record LlmUsageRecorded(
    Long accountId,
    Long snapshotId,
    String purpose,
    String promptId,
    String provider,
    String model,
    Long inputTokens,
    Long outputTokens,
    Long totalTokens,
    Instant occurredAt,
    BigDecimal estimatedCost
) {
    public LlmUsageRecorded(
        Long accountId,
        Long snapshotId,
        String purpose,
        String promptId,
        String provider,
        String model,
        Long inputTokens,
        Long outputTokens,
        Long totalTokens,
        Instant occurredAt
    ) {
        this(accountId, snapshotId, purpose, promptId, provider, model,
            inputTokens, outputTokens, totalTokens, occurredAt, null);
    }
}
