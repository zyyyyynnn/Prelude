package com.prelude.interview.application.repository;

import com.prelude.interview.domain.InterviewTurn;

import java.time.LocalDateTime;
import java.util.List;

public interface InterviewTurnRepository {

    int addForUserMessage(Long sessionId, Long userMessageId, LocalDateTime startedAt);

    InterviewTurn findByUserMessageId(Long userMessageId);

    List<InterviewTurn> listBySessionId(Long sessionId);

    int start(Long userMessageId);

    int restart(Long userMessageId, LocalDateTime startedAt);

    int complete(Long userMessageId, Long assistantMessageId, LocalDateTime completedAt);

    int fail(Long userMessageId, String error, LocalDateTime completedAt);

    int supersede(Long userMessageId, LocalDateTime completedAt);
}
