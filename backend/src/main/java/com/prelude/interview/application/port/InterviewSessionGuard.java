package com.prelude.interview.application.port;

/**
 * Narrow session ownership and ongoing-state check for cross-module interview consumers.
 */
public interface InterviewSessionGuard {

    boolean isOngoing(Long accountId, Long sessionId);
}
