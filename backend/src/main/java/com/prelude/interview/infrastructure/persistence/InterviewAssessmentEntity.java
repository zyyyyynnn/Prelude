package com.prelude.interview.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import com.prelude.interview.domain.InterviewAssessment;
import com.prelude.interview.domain.InterviewAssessmentStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("interview_assessment")
public class InterviewAssessmentEntity {

    private Long id;
    private Long accountId;
    private Long turnId;
    private Long userMessageId;
    private InterviewAssessmentStatus status;
    private Integer score;
    private String hint;
    private String error;
    private LocalDateTime assessedAt;

    public static InterviewAssessmentEntity of(InterviewAssessment assessment) {
        InterviewAssessmentEntity entity = new InterviewAssessmentEntity();
        entity.setId(assessment.getId());
        entity.setAccountId(assessment.getAccountId());
        entity.setTurnId(assessment.getTurnId());
        entity.setUserMessageId(assessment.getUserMessageId());
        entity.setStatus(assessment.getStatus());
        entity.setScore(assessment.getScore());
        entity.setHint(assessment.getHint());
        entity.setError(assessment.getError());
        entity.setAssessedAt(assessment.getAssessedAt());
        return entity;
    }

    public InterviewAssessment toDomain() {
        InterviewAssessment assessment = new InterviewAssessment();
        assessment.setId(id);
        assessment.setAccountId(accountId);
        assessment.setTurnId(turnId);
        assessment.setUserMessageId(userMessageId);
        assessment.setStatus(status);
        assessment.setScore(score);
        assessment.setHint(hint);
        assessment.setError(error);
        assessment.setAssessedAt(assessedAt);
        return assessment;
    }
}
