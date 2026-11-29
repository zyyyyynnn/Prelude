package com.prelude.interview.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import com.prelude.interview.domain.InterviewTurn;
import com.prelude.interview.domain.InterviewTurnStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("interview_turn")
public class InterviewTurnEntity {

    private Long id;
    private Long accountId;
    private Long sessionId;
    private Long userMessageId;
    private Long assistantMessageId;
    private InterviewTurnStatus status;
    private String error;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;

    public static InterviewTurnEntity of(InterviewTurn turn) {
        InterviewTurnEntity entity = new InterviewTurnEntity();
        entity.setId(turn.getId());
        entity.setAccountId(turn.getAccountId());
        entity.setSessionId(turn.getSessionId());
        entity.setUserMessageId(turn.getUserMessageId());
        entity.setAssistantMessageId(turn.getAssistantMessageId());
        entity.setStatus(turn.getStatus());
        entity.setError(turn.getError());
        entity.setStartedAt(turn.getStartedAt());
        entity.setCompletedAt(turn.getCompletedAt());
        return entity;
    }

    public InterviewTurn toDomain() {
        InterviewTurn turn = new InterviewTurn();
        turn.setId(id);
        turn.setAccountId(accountId);
        turn.setSessionId(sessionId);
        turn.setUserMessageId(userMessageId);
        turn.setAssistantMessageId(assistantMessageId);
        turn.setStatus(status);
        turn.setError(error);
        turn.setStartedAt(startedAt);
        turn.setCompletedAt(completedAt);
        return turn;
    }
}
