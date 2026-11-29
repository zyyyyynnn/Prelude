package com.prelude.interview.domain;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class InterviewTurn {

    private Long id;
    private Long accountId;
    private Long sessionId;
    private Long userMessageId;
    private Long assistantMessageId;
    private InterviewTurnStatus status;
    private String error;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
}
