package com.prelude.interview.application;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record InterviewDomainDetails(
    Long sessionId,
    Contract contract,
    List<Turn> turns,
    List<Assessment> assessments
) {
    public record Contract(
        Long id,
        Long modelExecutionSnapshotId,
        String targetPosition,
        String model,
        String reasoningLevel,
        String workflowVersion,
        Map<String, Object> capabilityVersions,
        Map<String, Object> rubric,
        String contextSnapshotId,
        Long executionRunId,
        LocalDateTime frozenAt
    ) {
    }

    public record Turn(
        Long id,
        Long userMessageId,
        Long assistantMessageId,
        String status,
        String error,
        LocalDateTime startedAt,
        LocalDateTime completedAt
    ) {
    }

    public record Assessment(
        Long id,
        Long turnId,
        Long userMessageId,
        String status,
        Integer score,
        String hint,
        String error,
        LocalDateTime assessedAt
    ) {
    }
}
