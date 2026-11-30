package com.prelude.interview.application;

public record InterviewExecutionContract(
    Long modelExecutionSnapshotId,
    String targetPosition,
    String workflowVersion,
    String chatPromptId,
    String judgePromptId,
    String reportPromptId,
    String summaryPromptId,
    String chatPrompt,
    String judgePrompt,
    String reportPrompt,
    String summaryPrompt,
    int scoreMin,
    int scoreMax,
    int hintMaxLength
) {
}
