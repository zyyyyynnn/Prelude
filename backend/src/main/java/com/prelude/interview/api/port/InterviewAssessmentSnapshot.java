package com.prelude.interview.api.port;

public record InterviewAssessmentSnapshot(
    Long userMessageId,
    String status,
    Integer score,
    String hint,
    String error
) {
}
