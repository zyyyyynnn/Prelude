package com.prelude.interview.application;

import com.prelude.interview.application.port.JudgeOutcome;
import com.prelude.interview.application.port.JudgeResult;
import com.prelude.interview.application.repository.InterviewAssessmentRepository;
import com.prelude.interview.application.repository.InterviewMessageRepository;
import com.prelude.interview.application.repository.InterviewTurnRepository;
import com.prelude.interview.domain.AssessmentStatus;
import com.prelude.interview.domain.InterviewAssessment;
import com.prelude.interview.domain.InterviewAssessmentStatus;
import com.prelude.interview.domain.InterviewMessage;
import com.prelude.interview.domain.InterviewTurn;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InterviewAssessmentWriterTest {

    private final InterviewMessageRepository messages = mock(InterviewMessageRepository.class);
    private final InterviewTurnRepository turns = mock(InterviewTurnRepository.class);
    private final InterviewAssessmentRepository assessments = mock(InterviewAssessmentRepository.class);
    private final InterviewAssessmentWriter writer = new InterviewAssessmentWriter(messages, turns, assessments);

    @Test
    void persistsUnderAMessageLock() {
        InterviewMessage message = message(AssessmentStatus.PENDING, null);
        when(messages.findByIdForUpdate(11L)).thenReturn(message);
        when(messages.updateAssessmentIfPending(any())).thenReturn(1);
        when(turns.findByUserMessageId(11L)).thenReturn(turn());
        when(assessments.update(any())).thenReturn(1);

        JudgeOutcome outcome = writer.persist(message, new JudgeResult(8, "hint", "{}"), null);

        assertThat(outcome.status()).isEqualTo(JudgeOutcome.Status.COMPLETED);
        verify(messages).findByIdForUpdate(11L);
        verify(assessments).update(any());
    }

    @Test
    void aSupersededMessageCannotBeRescored() {
        InterviewMessage message = message(AssessmentStatus.PENDING, 99L);
        when(messages.findByIdForUpdate(11L)).thenReturn(message);
        when(turns.findByUserMessageId(11L)).thenReturn(turn());
        when(assessments.update(any())).thenReturn(1);

        JudgeOutcome outcome = writer.persist(message, new JudgeResult(8, "hint", "{}"), null);

        assertThat(outcome.status()).isEqualTo(JudgeOutcome.Status.SUPERSEDED);
        verify(messages, never()).updateAssessmentIfPending(any());
    }

    @Test
    void syncPreservesTheFirstAssessmentTimestamp() {
        InterviewMessage message = message(AssessmentStatus.SCORED, null);
        message.setScore(8);
        when(messages.findByIdForUpdate(11L)).thenReturn(message);
        when(turns.findByUserMessageId(11L)).thenReturn(turn());
        InterviewAssessment existing = new InterviewAssessment();
        existing.setStatus(InterviewAssessmentStatus.SCORED);
        existing.setAssessedAt(LocalDateTime.of(2026, 9, 3, 10, 0));
        when(assessments.findByUserMessageId(11L)).thenReturn(existing);
        when(assessments.update(any())).thenReturn(1);

        writer.sync(message);

        var captor = org.mockito.ArgumentCaptor.forClass(InterviewAssessment.class);
        verify(assessments).update(captor.capture());
        assertThat(captor.getValue().getAssessedAt()).isEqualTo(existing.getAssessedAt());
    }

    private InterviewMessage message(AssessmentStatus status, Long supersededBy) {
        InterviewMessage message = new InterviewMessage();
        message.setId(11L);
        message.setRole("user");
        message.setAssessmentStatus(status);
        message.setSupersededByMessageId(supersededBy);
        return message;
    }

    private InterviewTurn turn() {
        InterviewTurn turn = new InterviewTurn();
        turn.setId(21L);
        turn.setUserMessageId(11L);
        return turn;
    }
}
