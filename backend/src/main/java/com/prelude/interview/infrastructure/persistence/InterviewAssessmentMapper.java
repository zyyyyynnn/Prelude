package com.prelude.interview.infrastructure.persistence;

import org.apache.ibatis.annotations.Insert;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.prelude.interview.domain.InterviewAssessmentStatus;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

public interface InterviewAssessmentMapper extends BaseMapper<InterviewAssessmentEntity> {

    @Insert("""
        INSERT INTO interview_assessment (account_id, turn_id, user_message_id, status)
        SELECT account_id, id, user_message_id, 'PENDING'
        FROM interview_turn WHERE user_message_id = #{userMessageId}
        """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertPendingForUserMessage(InterviewAssessmentEntity assessment);

    default InterviewAssessmentEntity findByUserMessageId(Long userMessageId) {
        return selectOne(new LambdaQueryWrapper<InterviewAssessmentEntity>()
            .eq(InterviewAssessmentEntity::getUserMessageId, userMessageId));
    }

    default List<InterviewAssessmentEntity> listBySessionId(Long sessionId) {
        return selectList(new LambdaQueryWrapper<InterviewAssessmentEntity>()
            .apply("turn_id IN (SELECT id FROM interview_turn WHERE session_id = {0})", sessionId)
            .orderByAsc(InterviewAssessmentEntity::getId));
    }

    @Select("""
        SELECT COUNT(*)
        FROM interview_assessment assessment
        JOIN interview_turn turn ON turn.id = assessment.turn_id
        WHERE turn.session_id = #{sessionId} AND assessment.status = 'PENDING'
        """)
    long countPendingBySession(@Param("sessionId") Long sessionId);

    default int update(InterviewAssessmentEntity assessment) {
        return update(null, new LambdaUpdateWrapper<InterviewAssessmentEntity>()
            .set(InterviewAssessmentEntity::getStatus, assessment.getStatus())
            .set(InterviewAssessmentEntity::getScore, assessment.getScore())
            .set(InterviewAssessmentEntity::getHint, assessment.getHint())
            .set(InterviewAssessmentEntity::getError, assessment.getError())
            .set(InterviewAssessmentEntity::getAssessedAt, assessment.getAssessedAt())
            .eq(InterviewAssessmentEntity::getUserMessageId, assessment.getUserMessageId()));
    }

    @Update("""
        UPDATE interview_assessment
        SET status = 'SUPERSEDED', score = NULL, hint = NULL, error = NULL,
            assessed_at = COALESCE(assessed_at, #{assessedAt})
        WHERE user_message_id = #{userMessageId}
        """)
    int supersede(@Param("userMessageId") Long userMessageId, @Param("assessedAt") LocalDateTime assessedAt);

    default int setPending(Long userMessageId) {
        return update(null, new LambdaUpdateWrapper<InterviewAssessmentEntity>()
            .set(InterviewAssessmentEntity::getStatus, InterviewAssessmentStatus.PENDING)
            .set(InterviewAssessmentEntity::getScore, null)
            .set(InterviewAssessmentEntity::getHint, null)
            .set(InterviewAssessmentEntity::getError, null)
            .set(InterviewAssessmentEntity::getAssessedAt, null)
            .eq(InterviewAssessmentEntity::getUserMessageId, userMessageId));
    }
}
