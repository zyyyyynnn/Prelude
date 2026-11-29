package com.prelude.interview.application;

import com.prelude.BusinessException;
import com.prelude.interview.application.repository.InterviewAssessmentRepository;
import com.prelude.interview.application.repository.InterviewTurnRepository;
import com.prelude.interview.domain.InterviewTurn;
import com.prelude.interview.domain.InterviewTurnStatus;
import java.time.LocalDateTime;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class InterviewTurnService {

    private final InterviewTurnRepository turnRepository;
    private final InterviewAssessmentRepository assessmentRepository;

    @Transactional(rollbackFor = Exception.class)
    public void create(Long sessionId, Long userMessageId) {
        if (turnRepository.addForUserMessage(sessionId, userMessageId, LocalDateTime.now()) != 1
            || assessmentRepository.addPendingForUserMessage(userMessageId) != 1) {
            throw new IllegalStateException("Failed to create interview turn for message " + userMessageId);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void start(Long userMessageId) {
        InterviewTurn turn = requireTurn(userMessageId);
        if (turn.getStatus() == InterviewTurnStatus.STARTED) {
            return;
        }
        if (turn.getStatus() != InterviewTurnStatus.FAILED
            || turnRepository.restart(userMessageId, LocalDateTime.now()) != 1) {
            throw BusinessException.badRequest("当前回答轮次不可重试");
        }
    }

    public void complete(Long userMessageId, Long assistantMessageId) {
        InterviewTurn turn = requireTurn(userMessageId);
        if (turn.getStatus() != InterviewTurnStatus.STARTED) {
            throw BusinessException.badRequest("当前回答轮次已完成或已被取代");
        }
        if (turnRepository.complete(userMessageId, assistantMessageId, LocalDateTime.now()) != 1) {
            throw new IllegalStateException("Failed to complete interview turn for message " + userMessageId);
        }
    }

    public void fail(Long userMessageId, String error) {
        InterviewTurn turn = turnRepository.findByUserMessageId(userMessageId);
        if (turn != null && turn.getStatus() == InterviewTurnStatus.STARTED) {
            if (turnRepository.fail(userMessageId, error, LocalDateTime.now()) != 1) {
                throw new IllegalStateException("Failed to fail interview turn for message " + userMessageId);
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void supersede(Long userMessageId) {
        InterviewTurn turn = requireTurn(userMessageId);
        if (turn.getStatus() == InterviewTurnStatus.SUPERSEDED) {
            throw BusinessException.badRequest("原回答已被其他回答取代");
        }
        LocalDateTime now = LocalDateTime.now();
        if (turnRepository.supersede(userMessageId, now) != 1
            || assessmentRepository.supersede(userMessageId, now) != 1) {
            throw new IllegalStateException("Failed to supersede interview turn for message " + userMessageId);
        }
    }

    private InterviewTurn requireTurn(Long userMessageId) {
        InterviewTurn turn = turnRepository.findByUserMessageId(userMessageId);
        if (turn == null) {
            throw new IllegalStateException("Interview turn does not exist for message " + userMessageId);
        }
        return turn;
    }
}
