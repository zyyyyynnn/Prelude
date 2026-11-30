package com.prelude.artifact.application;

import com.prelude.artifact.application.GenerateInterviewReport.GenerationResult;
import com.prelude.artifact.application.GenerateInterviewReport.Outcome;
import com.prelude.artifact.application.port.AnalyticsRepository;
import com.prelude.interview.api.port.InterviewReportPort;
import com.prelude.jobs.integration.JobWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReportJobCompletion {

    private final JobWorker jobWorker;
    private final InterviewReportPort interviewReportPort;
    private final AnalyticsRepository analyticsRepository;

    @Transactional(rollbackFor = Exception.class)
    public boolean complete(
        String jobId,
        int attemptNumber,
        Long sessionId,
        GenerationResult result
    ) {
        if (!jobWorker.complete(jobId, attemptNumber)) {
            log.info("Ignoring stale report completion for job {} attempt {}", jobId, attemptNumber);
            return false;
        }
        if (result.outcome() == Outcome.SKIPPED) {
            return true;
        }

        if (!interviewReportPort.completeReport(sessionId, result.reportJson())) {
            throw new IllegalStateException(
                "Report session lost generating state before finalization: " + sessionId);
        }
        persistAnalytics(sessionId, result);
        return true;
    }

    private void persistAnalytics(Long sessionId, GenerationResult result) {
        if (result.scoreHistory() != null) {
            analyticsRepository.replaceScore(result.scoreHistory());
        }
        analyticsRepository.replaceWeaknesses(sessionId, result.weaknesses());
    }
}
