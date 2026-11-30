package com.prelude.jobs.integration;

public record BackgroundJobCancelled(
    String jobId,
    String type,
    Long accountId,
    Long subjectId
) {
}
