package com.prelude.interview.application.port;

public interface InterviewTurnPort {

    InterviewTurnResult execute(InterviewTurnCommand command, InterviewTurnSink sink);

    JudgeOutcome judgeAndPersist(Long sessionId, Long messageId);

    void summarizeIfNeeded(Long sessionId);
}
