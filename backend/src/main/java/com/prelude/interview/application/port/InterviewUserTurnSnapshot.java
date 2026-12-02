package com.prelude.interview.application.port;

import java.time.LocalDateTime;

public record InterviewUserTurnSnapshot(
    Long messageId,
    Long sessionId,
    String content,
    Integer seqNum,
    LocalDateTime createdAt
) {
}
