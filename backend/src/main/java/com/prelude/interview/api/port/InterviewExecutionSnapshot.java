package com.prelude.interview.api.port;

public record InterviewExecutionSnapshot(
    Long modelExecutionSnapshotId,
    String targetPosition,
    String workflowVersion,
    String reportPromptId,
    String reportPrompt
) {
}
