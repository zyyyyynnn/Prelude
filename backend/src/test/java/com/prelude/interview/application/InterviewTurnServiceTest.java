package com.prelude.interview.application;

import com.prelude.BusinessException;
import com.prelude.interview.application.repository.InterviewAssessmentRepository;
import com.prelude.interview.application.repository.InterviewTurnRepository;
import com.prelude.interview.domain.InterviewTurn;
import com.prelude.interview.domain.InterviewTurnStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InterviewTurnServiceTest {

    private final InterviewTurnRepository turns = mock(InterviewTurnRepository.class);
    private final InterviewAssessmentRepository assessments = mock(InterviewAssessmentRepository.class);
    private final InterviewTurnService service = new InterviewTurnService(turns, assessments);

    @Test
    void createsTurnAndPendingAssessmentTogether() {
        when(turns.addForUserMessage(eq(41L), eq(12L), any())).thenReturn(1);
        when(assessments.addPendingForUserMessage(12L)).thenReturn(1);

        service.create(41L, 12L);

        verify(turns).addForUserMessage(eq(41L), eq(12L), any());
        verify(assessments).addPendingForUserMessage(12L);
    }

    @Test
    void failsCreationWhenAssessmentCannotBeCreated() {
        when(turns.addForUserMessage(eq(41L), eq(12L), any())).thenReturn(1);
        when(assessments.addPendingForUserMessage(12L)).thenReturn(0);

        assertThatThrownBy(() -> service.create(41L, 12L))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Failed to create interview turn");
    }

    @Test
    void completesOnlyAStartedTurn() {
        when(turns.findByUserMessageId(12L)).thenReturn(turn(InterviewTurnStatus.STARTED));
        when(turns.complete(eq(12L), eq(13L), any())).thenReturn(1);

        service.complete(12L, 13L);

        verify(turns).complete(eq(12L), eq(13L), any());
    }

    @Test
    void supersedesTurnAndAssessment() {
        when(turns.findByUserMessageId(12L)).thenReturn(turn(InterviewTurnStatus.COMPLETED));
        when(turns.supersede(eq(12L), any())).thenReturn(1);
        when(assessments.supersede(eq(12L), any())).thenReturn(1);

        service.supersede(12L);

        verify(turns).supersede(eq(12L), any());
        verify(assessments).supersede(eq(12L), any());
    }

    @Test
    void restartsOnlyFailedTurns() {
        when(turns.findByUserMessageId(12L)).thenReturn(turn(InterviewTurnStatus.FAILED));
        when(turns.restart(eq(12L), any())).thenReturn(1);

        service.start(12L);

        verify(turns).restart(eq(12L), any());
    }

    @Test
    void rejectsRestartOfCompletedTurns() {
        when(turns.findByUserMessageId(12L)).thenReturn(turn(InterviewTurnStatus.COMPLETED));

        assertThatThrownBy(() -> service.start(12L))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("不可重试");
        verify(turns, never()).restart(any(), any());
    }

    @Test
    void failureDoesNotOverwriteTerminalTurns() {
        when(turns.findByUserMessageId(12L)).thenReturn(turn(InterviewTurnStatus.COMPLETED));

        service.fail(12L, "late failure");

        verify(turns, never()).fail(any(), any(), any());
    }

    private InterviewTurn turn(InterviewTurnStatus status) {
        InterviewTurn turn = new InterviewTurn();
        turn.setId(21L);
        turn.setUserMessageId(12L);
        turn.setStatus(status);
        turn.setStartedAt(LocalDateTime.now().minusMinutes(1));
        return turn;
    }
}
