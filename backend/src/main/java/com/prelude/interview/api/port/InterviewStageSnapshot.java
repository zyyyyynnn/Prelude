package com.prelude.interview.api.port;

import java.time.LocalDateTime;

public record InterviewStageSnapshot(
    Long id,
    Long sessionId,
    String stageName,
    int boundarySeq,
    LocalDateTime startedAt,
    LocalDateTime endedAt
) {
}
