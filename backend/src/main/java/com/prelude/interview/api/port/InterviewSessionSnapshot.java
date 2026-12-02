package com.prelude.interview.api.port;

import java.time.LocalDateTime;

public record InterviewSessionSnapshot(
    Long id,
    Long accountId,
    String targetPosition,
    Long modelExecutionSnapshotId,
    String status,
    String summary,
    String summaryReport
) {
}
