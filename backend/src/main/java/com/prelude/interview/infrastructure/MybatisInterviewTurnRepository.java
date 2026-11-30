package com.prelude.interview.infrastructure;

import com.prelude.interview.application.repository.InterviewTurnRepository;
import com.prelude.interview.domain.InterviewTurn;
import com.prelude.interview.infrastructure.persistence.InterviewTurnEntity;
import com.prelude.interview.infrastructure.persistence.InterviewTurnMapper;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MybatisInterviewTurnRepository implements InterviewTurnRepository {

    private final InterviewTurnMapper turnMapper;

    @Override
    public int addForUserMessage(Long sessionId, Long userMessageId, LocalDateTime startedAt) {
        InterviewTurnEntity entity = new InterviewTurnEntity();
        entity.setSessionId(sessionId);
        entity.setUserMessageId(userMessageId);
        entity.setStartedAt(startedAt);
        return turnMapper.insertForUserMessage(entity);
    }

    @Override
    public InterviewTurn findByUserMessageId(Long userMessageId) {
        InterviewTurnEntity entity = turnMapper.findByUserMessageId(userMessageId);
        return entity == null ? null : entity.toDomain();
    }

    @Override
    public List<InterviewTurn> listBySessionId(Long sessionId) {
        return turnMapper.listBySessionId(sessionId).stream().map(InterviewTurnEntity::toDomain).toList();
    }

    @Override
    public int start(Long userMessageId) {
        return turnMapper.findByUserMessageId(userMessageId) == null ? 0 : 1;
    }

    @Override
    public int restart(Long userMessageId, LocalDateTime startedAt) {
        return turnMapper.restart(userMessageId, startedAt);
    }

    @Override
    public int complete(Long userMessageId, Long assistantMessageId, LocalDateTime completedAt) {
        return turnMapper.complete(userMessageId, assistantMessageId, completedAt);
    }

    @Override
    public int fail(Long userMessageId, String error, LocalDateTime completedAt) {
        return turnMapper.fail(userMessageId, error, completedAt);
    }

    @Override
    public int supersede(Long userMessageId, LocalDateTime completedAt) {
        return turnMapper.supersede(userMessageId, completedAt);
    }
}
