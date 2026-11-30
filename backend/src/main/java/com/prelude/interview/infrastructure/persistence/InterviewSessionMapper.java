package com.prelude.interview.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.prelude.interview.integration.InterviewSessionStatus;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

public interface InterviewSessionMapper extends BaseMapper<InterviewSessionEntity> {

    @Update("""
        UPDATE interview_session
        SET status = #{toStatus}
        WHERE id = #{sessionId}
          AND account_id = #{accountId}
          AND status = #{fromStatus}
        """)
    int transitionStatusOwnedWire(
        @Param("sessionId") Long sessionId,
        @Param("accountId") Long accountId,
        @Param("fromStatus") String fromStatus,
        @Param("toStatus") String toStatus
    );

    default int transitionStatusOwned(
        Long sessionId,
        Long accountId,
        InterviewSessionStatus fromStatus,
        InterviewSessionStatus toStatus
    ) {
        return transitionStatusOwnedWire(sessionId, accountId, fromStatus.wire(), toStatus.wire());
    }

    @Select("SELECT status FROM interview_session WHERE id = #{sessionId} FOR UPDATE")
    String lockAppendOrder(@Param("sessionId") Long sessionId);

    @Select("SELECT * FROM interview_session WHERE id = #{sessionId} FOR UPDATE")
    InterviewSessionEntity selectByIdForUpdate(@Param("sessionId") java.io.Serializable sessionId);

    @Update("""
        UPDATE interview_session
        SET summary = #{summary}
        WHERE id = #{sessionId}
          AND status = #{fromStatus}
        """)
    int updateSummaryIfStatusWire(
        @Param("sessionId") Long sessionId,
        @Param("summary") String summary,
        @Param("fromStatus") String fromStatus
    );

    default int updateSummaryIfStatus(
        Long sessionId,
        String summary,
        InterviewSessionStatus fromStatus
    ) {
        return updateSummaryIfStatusWire(sessionId, summary, fromStatus.wire());
    }

    @Update("""
        UPDATE interview_session
        SET status = #{toStatus}, summary_report = #{reportJson}
        WHERE id = #{sessionId}
          AND status = #{fromStatus}
        """)
    int completeReportIfStatusWire(
        @Param("sessionId") Long sessionId,
        @Param("reportJson") String reportJson,
        @Param("fromStatus") String fromStatus,
        @Param("toStatus") String toStatus
    );

    default int completeReportIfStatus(
        Long sessionId,
        String reportJson,
        InterviewSessionStatus fromStatus,
        InterviewSessionStatus toStatus
    ) {
        return completeReportIfStatusWire(sessionId, reportJson, fromStatus.wire(), toStatus.wire());
    }

    @Update("""
        UPDATE interview_session
        SET status = #{toStatus}
        WHERE id = #{sessionId}
          AND status = #{fromStatus}
        """)
    int transitionStatusWire(
        @Param("sessionId") Long sessionId,
        @Param("fromStatus") String fromStatus,
        @Param("toStatus") String toStatus
    );

    default int transitionStatus(
        Long sessionId,
        InterviewSessionStatus fromStatus,
        InterviewSessionStatus toStatus
    ) {
        return transitionStatusWire(sessionId, fromStatus.wire(), toStatus.wire());
    }

    @Update("""
        UPDATE interview_session
        SET pinned_at = #{pinnedAt,jdbcType=TIMESTAMP}
        WHERE id = #{sessionId}
          AND account_id = #{accountId}
        """)
    int updatePinnedAt(
        @Param("sessionId") Long sessionId,
        @Param("accountId") Long accountId,
        @Param("pinnedAt") LocalDateTime pinnedAt
    );

    @Delete("DELETE FROM interview_session WHERE id = #{sessionId} AND account_id = #{accountId}")
    int deleteOwned(@Param("sessionId") Long sessionId, @Param("accountId") Long accountId);

    default List<InterviewSessionEntity> listByUser(Long accountId) {
        return selectList(new LambdaQueryWrapper<InterviewSessionEntity>()
            .eq(InterviewSessionEntity::getAccountId, accountId)
            .last("ORDER BY pinned_at IS NULL, pinned_at DESC, created_at DESC"));
    }
}
