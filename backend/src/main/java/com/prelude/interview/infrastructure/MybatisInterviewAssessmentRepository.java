package com.prelude.interview.infrastructure;

import com.prelude.interview.application.repository.InterviewAssessmentRepository;
import com.prelude.interview.domain.InterviewAssessment;
import com.prelude.interview.infrastructure.persistence.InterviewAssessmentEntity;
import com.prelude.interview.infrastructure.persistence.InterviewAssessmentMapper;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MybatisInterviewAssessmentRepository implements InterviewAssessmentRepository {

    private final InterviewAssessmentMapper assessmentMapper;

    @Override
    public int addPendingForUserMessage(Long userMessageId) {
        InterviewAssessmentEntity entity = new InterviewAssessmentEntity();
        entity.setUserMessageId(userMessageId);
        return assessmentMapper.insertPendingForUserMessage(entity);
    }

    @Override
    public InterviewAssessment findByUserMessageId(Long userMessageId) {
        InterviewAssessmentEntity entity = assessmentMapper.findByUserMessageId(userMessageId);
        return entity == null ? null : entity.toDomain();
    }

    @Override
    public List<InterviewAssessment> listBySessionId(Long sessionId) {
        return assessmentMapper.listBySessionId(sessionId).stream()
            .map(InterviewAssessmentEntity::toDomain)
            .toList();
    }

    @Override
    public long countPendingBySession(Long sessionId) {
        return assessmentMapper.countPendingBySession(sessionId);
    }

    @Override
    public int update(InterviewAssessment assessment) {
        return assessmentMapper.update(InterviewAssessmentEntity.of(assessment));
    }

    @Override
    public int supersede(Long userMessageId, LocalDateTime assessedAt) {
        return assessmentMapper.supersede(userMessageId, assessedAt);
    }
}
