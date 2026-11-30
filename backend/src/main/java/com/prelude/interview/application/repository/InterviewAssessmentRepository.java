package com.prelude.interview.application.repository;

import com.prelude.interview.domain.InterviewAssessment;

import java.time.LocalDateTime;
import java.util.List;

public interface InterviewAssessmentRepository {

    int addPendingForUserMessage(Long userMessageId);

    InterviewAssessment findByUserMessageId(Long userMessageId);

    List<InterviewAssessment> listBySessionId(Long sessionId);

    long countPendingBySession(Long sessionId);

    int update(InterviewAssessment assessment);

    int supersede(Long userMessageId, LocalDateTime assessedAt);
}
