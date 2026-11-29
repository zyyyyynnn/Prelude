package com.prelude.interview.infrastructure.persistence;

import org.apache.ibatis.annotations.Insert;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.prelude.interview.domain.InterviewTurnStatus;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

public interface InterviewTurnMapper extends BaseMapper<InterviewTurnEntity> {

    @Insert("""
        INSERT INTO interview_turn (account_id, session_id, user_message_id, status, started_at)
        SELECT account_id, #{sessionId}, #{userMessageId}, 'STARTED', #{startedAt}
        FROM interview_session WHERE id = #{sessionId}
        """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertForUserMessage(InterviewTurnEntity turn);

    default InterviewTurnEntity findByUserMessageId(Long userMessageId) {
        return selectOne(new LambdaQueryWrapper<InterviewTurnEntity>()
            .eq(InterviewTurnEntity::getUserMessageId, userMessageId));
    }

    default List<InterviewTurnEntity> listBySessionId(Long sessionId) {
        return selectList(new LambdaQueryWrapper<InterviewTurnEntity>()
            .eq(InterviewTurnEntity::getSessionId, sessionId)
            .orderByAsc(InterviewTurnEntity::getStartedAt)
            .orderByAsc(InterviewTurnEntity::getId));
    }

    @Update("""
        UPDATE interview_turn
        SET assistant_message_id = #{assistantMessageId}, status = 'COMPLETED',
            error = NULL, completed_at = #{completedAt}
        WHERE user_message_id = #{userMessageId} AND status = 'STARTED'
        """)
    int complete(
        @Param("userMessageId") Long userMessageId,
        @Param("assistantMessageId") Long assistantMessageId,
        @Param("completedAt") LocalDateTime completedAt
    );

    @Update("""
        UPDATE interview_turn
        SET status = 'FAILED', error = #{error}, completed_at = #{completedAt}
        WHERE user_message_id = #{userMessageId} AND status = 'STARTED'
        """)
    int fail(
        @Param("userMessageId") Long userMessageId,
        @Param("error") String error,
        @Param("completedAt") LocalDateTime completedAt
    );

    @Update("""
        UPDATE interview_turn
        SET status = 'SUPERSEDED', error = NULL, completed_at = #{completedAt}
        WHERE user_message_id = #{userMessageId} AND status IN ('STARTED', 'FAILED', 'COMPLETED')
        """)
    int supersede(
        @Param("userMessageId") Long userMessageId,
        @Param("completedAt") LocalDateTime completedAt
    );

    @Update("""
        UPDATE interview_turn
        SET status = 'STARTED', error = NULL, started_at = #{startedAt}, completed_at = NULL
        WHERE user_message_id = #{userMessageId} AND status = 'FAILED'
        """)
    int restart(@Param("userMessageId") Long userMessageId, @Param("startedAt") LocalDateTime startedAt);
}
