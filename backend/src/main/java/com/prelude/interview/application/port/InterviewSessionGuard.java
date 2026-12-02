package com.prelude.interview.application.port;

public interface InterviewSessionGuard {

    boolean isOngoing(Long accountId, Long sessionId);
}
