package com.prelude.interview.application;

import com.prelude.interview.application.repository.InterviewAssessmentRepository;
import com.prelude.interview.application.repository.InterviewMessageRepository;
import com.prelude.interview.application.repository.InterviewTurnRepository;
import com.prelude.interview.application.port.JudgeOutcome;
import com.prelude.interview.application.port.JudgeResult;
import com.prelude.interview.domain.AssessmentStatus;
import com.prelude.interview.domain.InterviewAssessment;
import com.prelude.interview.domain.InterviewAssessmentStatus;
import com.prelude.interview.domain.InterviewMessage;
import com.prelude.interview.domain.InterviewTurn;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InterviewAssessmentWriter {

    private final InterviewMessageRepository messageRepository;
    private final InterviewTurnRepository turnRepository;
    private final InterviewAssessmentRepository assessmentRepository;

    @Transactional(rollbackFor = Exception.class)
    public JudgeOutcome persist(InterviewMessage userMessage, JudgeResult result, String error) {
        InterviewMessage current = messageRepository.findByIdForUpdate(userMessage.getId());
        if (current == null) {
            throw new IllegalStateException("Interview message disappeared during assessment");
        }
        if (current.getSupersededByMessageId() != null) {
            writeAssessment(current.getId(), InterviewAssessmentStatus.SUPERSEDED, null, null, null, LocalDateTime.now());
            return JudgeOutcome.superseded();
        }
        JudgeOutcome terminal = terminalOutcome(current);
        if (terminal != null) {
            syncLocked(current);
            return terminal;
        }
        InterviewMessage projection = new InterviewMessage();
        projection.setId(current.getId());
        projection.setScore(result == null ? null : result.score());
        projection.setHint(result == null ? null : result.hint());
        projection.setAssessmentStatus(result == null ? AssessmentStatus.UNSCORED : AssessmentStatus.SCORED);
        projection.setAssessmentError(error);
        if (messageRepository.updateAssessmentIfPending(projection) != 1) {
            throw new IllegalStateException("Failed to persist assessment for message " + current.getId());
        }
        writeAssessment(current.getId(), InterviewAssessmentStatus.valueOf(projection.getAssessmentStatus().name()),
            projection.getScore(), projection.getHint(), projection.getAssessmentError(), LocalDateTime.now());
        userMessage.setScore(projection.getScore());
        userMessage.setHint(projection.getHint());
        userMessage.setAssessmentStatus(projection.getAssessmentStatus());
        userMessage.setAssessmentError(projection.getAssessmentError());
        return result == null ? JudgeOutcome.unscored(error) : JudgeOutcome.completed(result);
    }

    private JudgeOutcome terminalOutcome(InterviewMessage message) {
        if (message == null || message.getAssessmentStatus() == null) {
            return null;
        }
        return switch (message.getAssessmentStatus()) {
            case SCORED -> {
                if (message.getScore() == null) {
                    throw new IllegalStateException("SCORED assessment is missing its score for message " + message.getId());
                }
                yield JudgeOutcome.completed(new JudgeResult(
                    message.getScore(), message.getHint(), null));
            }
            case UNSCORED -> JudgeOutcome.unscored(message.getAssessmentError());
            case PENDING -> null;
        };
    }

    @Transactional(rollbackFor = Exception.class)
    public void sync(InterviewMessage message) {
        InterviewMessage current = messageRepository.findByIdForUpdate(message.getId());
        if (current == null) {
            throw new IllegalStateException("Interview message disappeared during assessment");
        }
        syncLocked(current);
    }

    private void syncLocked(InterviewMessage message) {
        if (message.getSupersededByMessageId() != null) {
            writeAssessment(message.getId(), InterviewAssessmentStatus.SUPERSEDED, null, null, null, LocalDateTime.now());
            return;
        }
        AssessmentStatus status = message.getAssessmentStatus();
        if (status == null || status == AssessmentStatus.PENDING) {
            return;
        }
        writeAssessment(message.getId(), InterviewAssessmentStatus.valueOf(status.name()), message.getScore(),
            message.getHint(), message.getAssessmentError(), LocalDateTime.now());
    }

    private void writeAssessment(
        Long userMessageId,
        InterviewAssessmentStatus status,
        Integer score,
        String hint,
        String error,
        LocalDateTime assessedAt
    ) {
        InterviewTurn turn = turnRepository.findByUserMessageId(userMessageId);
        if (turn == null) {
            throw new IllegalStateException("Interview turn does not exist for message " + userMessageId);
        }
        InterviewAssessment existing = assessmentRepository.findByUserMessageId(userMessageId);
        if (existing != null && existing.getStatus() == InterviewAssessmentStatus.SUPERSEDED
            && status != InterviewAssessmentStatus.SUPERSEDED) {
            return;
        }
        InterviewAssessment assessment = new InterviewAssessment();
        assessment.setTurnId(turn.getId());
        assessment.setUserMessageId(userMessageId);
        assessment.setStatus(status);
        assessment.setScore(status == InterviewAssessmentStatus.SUPERSEDED ? null : score);
        assessment.setHint(status == InterviewAssessmentStatus.SUPERSEDED ? null : hint);
        assessment.setError(status == InterviewAssessmentStatus.SUPERSEDED ? null : error);
        assessment.setAssessedAt(existing != null && existing.getAssessedAt() != null
            ? existing.getAssessedAt()
            : assessedAt);
        if (assessmentRepository.update(assessment) != 1) {
            throw new IllegalStateException("Failed to persist assessment for message " + userMessageId);
        }
    }
}
