package com.prelude.interview.application.port;

public record InterviewTurnSessionSnapshot(
    Long sessionId,
    Long accountId,
    String targetPosition,
    Long modelExecutionSnapshotId
) {
}
