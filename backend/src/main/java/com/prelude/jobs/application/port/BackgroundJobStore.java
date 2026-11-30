package com.prelude.jobs.application.port;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface BackgroundJobStore {

    String PENDING = "PENDING";
    String RUNNING = "RUNNING";
    String SUCCEEDED = "SUCCEEDED";
    String FAILED = "FAILED";
    String CANCELLED = "CANCELLED";

    int DEFAULT_MAX_ATTEMPTS = 3;

    Optional<JobRow> findByOperationKey(String operationKey);

    Optional<JobRow> findByJobId(String jobId);

    List<String> findExpiredLeaseJobIds(LocalDateTime now, int limit);

    JobRow insertPending(String type, Long accountId, Long subjectId, String operationKey, String payloadJson);

    Optional<ClaimResult> claim(String jobId, LocalDateTime claimedAt, LocalDateTime leaseExpiresAt);

    int renewLease(String jobId, int attemptNumber, LocalDateTime leaseExpiresAt);

    int complete(String jobId, int attemptNumber, LocalDateTime finishedAt);

    int fail(String jobId, int attemptNumber, String sanitizedFailure, LocalDateTime finishedAt, boolean retry);

    int cancel(String jobId, LocalDateTime finishedAt);

    int transitionStaleClaim(JobRow job, LocalDateTime now, boolean retry, String reason);

    void interruptRunningAttempt(String jobId, int attemptNumber, String reason, LocalDateTime finishedAt);

    record JobRow(
        String jobId,
        String type,
        Long accountId,
        Long subjectId,
        String status,
        int attemptCount,
        int maxAttempts,
        LocalDateTime leaseExpiresAt,
        String lastError
    ) {
    }

    record ClaimResult(int attemptNumber) {
    }
}
