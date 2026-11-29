package com.prelude.interview.domain;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class InterviewContract {

    private Long id;
    private Long accountId;
    private Long sessionId;
    private Long resumeId;
    private Long positionId;
    private String targetPosition;
    private String jdText;
    private Long modelExecutionSnapshotId;
    private String model;
    private String reasoningLevel;
    private String workflowVersion;
    private String capabilityVersionsJson;
    private String rubricJson;
    private String contextSnapshotId;
    private String contextSnapshotJson;
    private Long executionRunId;
    private LocalDateTime frozenAt;
}
