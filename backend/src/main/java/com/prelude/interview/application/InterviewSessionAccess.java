package com.prelude.interview.application;

import com.prelude.interview.domain.InterviewSession;

public interface InterviewSessionAccess {

    long currentAccountId();

    InterviewSession requireOwned(Long sessionId, long accountId);

    InterviewSession requireOngoing(Long sessionId, long accountId);
}
