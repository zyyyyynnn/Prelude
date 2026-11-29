package com.prelude.interview.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import com.prelude.interview.domain.InterviewContract;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("interview_contract")
public class InterviewContractEntity {

    private Long id;
    private Long accountId;
    private Long sessionId;
    private Long resumeId;
    private Long positionId;
    private String targetPosition;
    private String jdText;
    private Long modelExecutionSnapshotId;
    private String model;
    private String reasoningLevel;
    private String workflowVersion;
    private String capabilityVersionsJson;
    private String rubricJson;
    private String contextSnapshotId;
    private String contextSnapshotJson;
    private Long executionRunId;
    private LocalDateTime frozenAt;

    public static InterviewContractEntity of(InterviewContract contract) {
        InterviewContractEntity entity = new InterviewContractEntity();
        entity.setId(contract.getId());
        entity.setAccountId(contract.getAccountId());
        entity.setSessionId(contract.getSessionId());
        entity.setResumeId(contract.getResumeId());
        entity.setPositionId(contract.getPositionId());
        entity.setTargetPosition(contract.getTargetPosition());
        entity.setJdText(contract.getJdText());
        entity.setModelExecutionSnapshotId(contract.getModelExecutionSnapshotId());
        entity.setModel(contract.getModel());
        entity.setReasoningLevel(contract.getReasoningLevel());
        entity.setWorkflowVersion(contract.getWorkflowVersion());
        entity.setCapabilityVersionsJson(contract.getCapabilityVersionsJson());
        entity.setRubricJson(contract.getRubricJson());
        entity.setContextSnapshotId(contract.getContextSnapshotId());
        entity.setContextSnapshotJson(contract.getContextSnapshotJson());
        entity.setExecutionRunId(contract.getExecutionRunId());
        entity.setFrozenAt(contract.getFrozenAt());
        return entity;
    }

    public InterviewContract toDomain() {
        InterviewContract contract = new InterviewContract();
        contract.setId(id);
        contract.setAccountId(accountId);
        contract.setSessionId(sessionId);
        contract.setResumeId(resumeId);
        contract.setPositionId(positionId);
        contract.setTargetPosition(targetPosition);
        contract.setJdText(jdText);
        contract.setModelExecutionSnapshotId(modelExecutionSnapshotId);
        contract.setModel(model);
        contract.setReasoningLevel(reasoningLevel);
        contract.setWorkflowVersion(workflowVersion);
        contract.setCapabilityVersionsJson(capabilityVersionsJson);
        contract.setRubricJson(rubricJson);
        contract.setContextSnapshotId(contextSnapshotId);
        contract.setContextSnapshotJson(contextSnapshotJson);
        contract.setExecutionRunId(executionRunId);
        contract.setFrozenAt(frozenAt);
        return contract;
    }
}
