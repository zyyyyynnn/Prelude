package com.prelude.interview.application.repository;

import com.prelude.interview.domain.InterviewContract;

public interface InterviewContractRepository {

    int add(InterviewContract contract);

    InterviewContract findBySessionId(Long sessionId);

    Long findIdBySessionId(Long sessionId);
}
