package com.prelude.interview.infrastructure;

import com.prelude.interview.application.repository.InterviewContractRepository;
import com.prelude.interview.domain.InterviewContract;
import com.prelude.interview.infrastructure.persistence.InterviewContractEntity;
import com.prelude.interview.infrastructure.persistence.InterviewContractMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MybatisInterviewContractRepository implements InterviewContractRepository {

    private final InterviewContractMapper contractMapper;

    @Override
    public int add(InterviewContract contract) {
        InterviewContractEntity entity = InterviewContractEntity.of(contract);
        int rows = contractMapper.insert(entity);
        contract.setId(entity.getId());
        return rows;
    }

    @Override
    public InterviewContract findBySessionId(Long sessionId) {
        InterviewContractEntity entity = contractMapper.findBySessionId(sessionId);
        return entity == null ? null : entity.toDomain();
    }

    @Override
    public Long findIdBySessionId(Long sessionId) {
        return contractMapper.findIdBySessionId(sessionId);
    }
}
