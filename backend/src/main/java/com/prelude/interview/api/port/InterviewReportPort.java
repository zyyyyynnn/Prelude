package com.prelude.interview.api.port;

import java.util.List;

public interface InterviewReportPort {

    InterviewSessionSnapshot findSession(Long sessionId);

    InterviewExecutionSnapshot findExecutionContract(Long sessionId);

    List<InterviewMessageSnapshot> listMessages(Long sessionId);

    List<InterviewAssessmentSnapshot> listAssessments(Long sessionId);

    List<InterviewStageSnapshot> listStages(Long sessionId);

    boolean completeReport(Long sessionId, String reportJson);

    void restoreOngoing(Long sessionId);
}
