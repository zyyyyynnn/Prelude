package com.prelude.interview.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.prelude.BusinessException;
import com.prelude.interview.application.repository.InterviewAssessmentRepository;
import com.prelude.interview.application.repository.InterviewSessionRepository;
import com.prelude.interview.domain.InterviewSession;
import com.prelude.interview.integration.InterviewSessionStatus;
import com.prelude.jobs.integration.BackgroundJobMessages;
import com.prelude.jobs.integration.JobDispatcher;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/**
 * Finish is a fenced ongoing-to-generating transition: a second finisher that lost the
 * CAS reports GENERATING and never schedules a second report job.
 */
class FinishInterviewStatusRaceTest {

    private final InterviewSessionAccess sessionAccess = mock(InterviewSessionAccess.class);
    private final InterviewSessionRepository sessions = mock(InterviewSessionRepository.class);
    private final InterviewAssessmentRepository assessments = mock(InterviewAssessmentRepository.class);
    private final JobDispatcher jobs = mock(JobDispatcher.class);
    private final InterviewStageManager stages = mock(InterviewStageManager.class);
    private final FinishInterview finishInterview =
        new FinishInterview(sessionAccess, sessions, assessments, jobs, stages);

    private InterviewSession session(String status) {
        InterviewSession session = new InterviewSession();
        session.setId(51L);
        session.setAccountId(7L);
        session.setStatus(InterviewSessionStatus.fromWire(status));
        return session;
    }

    @Test
    void theWinnerOfTheTransitionSchedulesExactlyOneReportJob() {
        when(sessionAccess.currentAccountId()).thenReturn(7L);
        when(sessionAccess.requireOwned(51L, 7L)).thenReturn(session("ongoing"));
        when(sessions.lockAppendOrder(51L)).thenReturn(InterviewSessionStatus.ONGOING);
        when(stages.currentStageNameForUpdate(51L)).thenReturn("closing");
        when(sessions.markGeneratingIfOngoing(51L, 7L)).thenReturn(1);
        when(jobs.request(any())).thenReturn(new BackgroundJobMessages.BackgroundJobRef("job-1", "op-1"));

        FinishInterviewResult result = finishInterview.execute(51L);

        assertThat(result.status()).isEqualTo("generating");
        assertThat(result.jobId()).isEqualTo("job-1");
        verify(jobs).request(any());
        InOrder order = inOrder(sessions, stages, assessments, jobs);
        order.verify(sessions).lockAppendOrder(51L);
        order.verify(stages).currentStageNameForUpdate(51L);
        order.verify(assessments).countPendingBySession(51L);
        order.verify(stages).closeCurrentStage(51L);
        order.verify(sessions).markGeneratingIfOngoing(51L, 7L);
        order.verify(jobs).request(any());
    }

    @Test
    void aLoserOfTheTransitionReportsGeneratingWithoutASecondJob() {
        when(sessionAccess.currentAccountId()).thenReturn(7L);
        when(sessionAccess.requireOwned(51L, 7L)).thenReturn(session("ongoing"));
        when(sessions.lockAppendOrder(51L)).thenReturn(InterviewSessionStatus.ONGOING);
        when(stages.currentStageNameForUpdate(51L)).thenReturn("closing");
        when(sessions.markGeneratingIfOngoing(51L, 7L)).thenReturn(0);

        FinishInterviewResult result = finishInterview.execute(51L);

        assertThat(result.status()).isEqualTo("generating");
        assertThat(result.jobId()).isNull();
        verify(jobs, never()).request(any());
    }

    @Test
    void pendingAssessmentPreventsTheReportJob() {
        when(sessionAccess.currentAccountId()).thenReturn(7L);
        when(sessionAccess.requireOwned(51L, 7L)).thenReturn(session("ongoing"));
        when(sessions.lockAppendOrder(51L)).thenReturn(InterviewSessionStatus.ONGOING);
        when(stages.currentStageNameForUpdate(51L)).thenReturn("closing");
        when(assessments.countPendingBySession(51L)).thenReturn(1L);

        assertThatThrownBy(() -> finishInterview.execute(51L))
            .isInstanceOfSatisfying(BusinessException.class, exception -> {
                assertThat(exception.getStatus()).isEqualTo(409);
                assertThat(exception.getCode()).isEqualTo("assessment_pending");
            });

        verify(sessions, never()).markGeneratingIfOngoing(anyLong(), anyLong());
        verify(stages, never()).closeCurrentStage(51L);
        verify(jobs, never()).request(any());
    }

    @Test
    void aSessionThatBecameGeneratingBeforeTheLockDoesNotScheduleAJob() {
        when(sessionAccess.currentAccountId()).thenReturn(7L);
        when(sessionAccess.requireOwned(51L, 7L)).thenReturn(session("ongoing"));
        when(sessions.lockAppendOrder(51L)).thenReturn(InterviewSessionStatus.GENERATING);

        FinishInterviewResult result = finishInterview.execute(51L);

        assertThat(result.status()).isEqualTo("generating");
        assertThat(result.jobId()).isNull();
        verify(assessments, never()).countPendingBySession(51L);
        verify(jobs, never()).request(any());
    }

    @Test
    void aSessionThatFinishedBeforeTheLockReturnsTheCurrentReport() {
        InterviewSession finished = session("finished");
        finished.setSummaryReport("{\"current\":true}");
        when(sessionAccess.currentAccountId()).thenReturn(7L);
        when(sessionAccess.requireOwned(51L, 7L)).thenReturn(session("ongoing"));
        when(sessions.lockAppendOrder(51L)).thenReturn(InterviewSessionStatus.FINISHED);
        when(sessions.selectByIdForUpdate(51L)).thenReturn(finished);

        FinishInterviewResult result = finishInterview.execute(51L);

        assertThat(result.status()).isEqualTo("finished");
        assertThat(result.summaryReport()).isEqualTo("{\"current\":true}");
        verify(jobs, never()).request(any());
    }

    @Test
    void anAlreadyGeneratingSessionIsReturnedAsIs() {
        when(sessionAccess.currentAccountId()).thenReturn(7L);
        when(sessionAccess.requireOwned(51L, 7L)).thenReturn(session("generating"));

        FinishInterviewResult result = finishInterview.execute(51L);

        assertThat(result.status()).isEqualTo("generating");
        verify(sessions, never()).markGeneratingIfOngoing(anyLong(), anyLong());
        verify(jobs, never()).request(any());
    }

    @Test
    void aFinishedSessionReturnsItsReport() {
        InterviewSession finished = session("finished");
        finished.setSummaryReport("{\"ok\":true}");
        when(sessionAccess.currentAccountId()).thenReturn(7L);
        when(sessionAccess.requireOwned(51L, 7L)).thenReturn(finished);

        FinishInterviewResult result = finishInterview.execute(51L);

        assertThat(result.status()).isEqualTo("finished");
        assertThat(result.summaryReport()).isEqualTo("{\"ok\":true}");
    }
}
