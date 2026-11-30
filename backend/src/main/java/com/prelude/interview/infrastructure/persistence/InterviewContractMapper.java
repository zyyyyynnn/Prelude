package com.prelude.interview.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface InterviewContractMapper extends BaseMapper<InterviewContractEntity> {

    default InterviewContractEntity findBySessionId(Long sessionId) {
        return selectOne(new LambdaQueryWrapper<InterviewContractEntity>()
            .eq(InterviewContractEntity::getSessionId, sessionId));
    }

    default InterviewContractEntity requireForUpdate(Long sessionId) {
        return selectOne(new LambdaQueryWrapper<InterviewContractEntity>()
            .eq(InterviewContractEntity::getSessionId, sessionId)
            .last("FOR UPDATE"));
    }

    @Select("SELECT id FROM interview_contract WHERE session_id = #{sessionId}")
    Long findIdBySessionId(@Param("sessionId") Long sessionId);
}
