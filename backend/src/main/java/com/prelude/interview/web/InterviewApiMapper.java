package com.prelude.interview.web;

import com.prelude.interview.api.InterviewAttachmentItemResponse;
import com.prelude.interview.api.InterviewDomainResponse;
import com.prelude.interview.api.InterviewFinishResponse;
import com.prelude.interview.api.InterviewMessageItemResponse;
import com.prelude.interview.api.InterviewMessagesResponse;
import com.prelude.interview.api.InterviewSessionItemResponse;
import com.prelude.interview.api.InterviewStageItemResponse;
import com.prelude.interview.api.InterviewStageUpdateResponse;
import com.prelude.interview.api.InterviewStartRequest;
import com.prelude.interview.api.InterviewStartResponse;
import com.prelude.interview.application.FinishInterviewResult;
import com.prelude.interview.application.InterviewDomainDetails;
import com.prelude.interview.application.InterviewMessageView;
import com.prelude.interview.application.InterviewSessionDetails;
import com.prelude.interview.application.InterviewSessionSummary;
import com.prelude.interview.application.InterviewStageView;
import com.prelude.interview.application.StartInterviewCommand;
import com.prelude.interview.application.StartInterviewResult;
import com.prelude.interview.application.UpdateInterviewStageResult;

final class InterviewApiMapper {

    private InterviewApiMapper() {
    }

    static StartInterviewCommand toCommand(InterviewStartRequest request) {
        return new StartInterviewCommand(
            request.getResumeId(),
            request.getPositionId(),
            request.getJdText(),
            request.getModel(),
            request.getReasoningLevel(),
            request.getAttachmentIds()
        );
    }

    static InterviewStartResponse toResponse(StartInterviewResult result) {
        return new InterviewStartResponse(
            result.sessionId(), result.targetPosition(), result.currentStage()
        );
    }

    static InterviewStageUpdateResponse toResponse(UpdateInterviewStageResult result) {
        return new InterviewStageUpdateResponse(result.stageName(), result.startedAt());
    }

    static InterviewFinishResponse toResponse(FinishInterviewResult result) {
        return new InterviewFinishResponse(
            result.sessionId(), result.summaryReport(), result.status(), result.jobId()
        );
    }

    static InterviewSessionItemResponse toResponse(InterviewSessionSummary summary) {
        return new InterviewSessionItemResponse(
            summary.sessionId(),
            summary.targetPosition(),
            summary.status(),
            summary.createdAt(),
            summary.currentStage(),
            summary.summaryReport(),
            summary.pinned()
        );
    }

    static InterviewDomainResponse toResponse(InterviewDomainDetails details) {
        return new InterviewDomainResponse(
            details.sessionId(),
            toResponse(details.contract()),
            details.turns().stream().map(InterviewApiMapper::toResponse).toList(),
            details.assessments().stream().map(InterviewApiMapper::toResponse).toList()
        );
    }

    private static InterviewDomainResponse.Contract toResponse(InterviewDomainDetails.Contract contract) {
        return new InterviewDomainResponse.Contract(
            contract.id(),
            contract.modelExecutionSnapshotId(),
            contract.targetPosition(),
            contract.model(),
            contract.reasoningLevel(),
            contract.workflowVersion(),
            contract.capabilityVersions(),
            contract.rubric(),
            contract.contextSnapshotId(),
            contract.executionRunId(),
            contract.frozenAt()
        );
    }

    private static InterviewDomainResponse.Turn toResponse(InterviewDomainDetails.Turn turn) {
        return new InterviewDomainResponse.Turn(
            turn.id(),
            turn.userMessageId(),
            turn.assistantMessageId(),
            turn.status(),
            turn.error(),
            turn.startedAt(),
            turn.completedAt()
        );
    }

    private static InterviewDomainResponse.Assessment toResponse(InterviewDomainDetails.Assessment assessment) {
        return new InterviewDomainResponse.Assessment(
            assessment.id(),
            assessment.turnId(),
            assessment.userMessageId(),
            assessment.status(),
            assessment.score(),
            assessment.hint(),
            assessment.error(),
            assessment.assessedAt()
        );
    }

    static InterviewMessagesResponse toResponse(InterviewSessionDetails details) {
        return new InterviewMessagesResponse(
            details.sessionId(),
            details.targetPosition(),
            details.status(),
            details.currentStage(),
            details.model(),
            details.reasoningLevel(),
            details.summaryReport(),
            details.stages().stream().map(InterviewApiMapper::toResponse).toList(),
            details.messages().stream().map(InterviewApiMapper::toResponse).toList(),
            details.resumeId(),
            details.positionId(),
            details.jdText(),
            details.attachments().stream()
                .map(item -> new InterviewAttachmentItemResponse(
                    item.id(), item.fileName(), item.mediaType(), item.size(), item.image()))
                .toList()
        );
    }

    private static InterviewStageItemResponse toResponse(InterviewStageView stage) {
        return new InterviewStageItemResponse(stage.stageName(), stage.startedAt(), stage.endedAt());
    }

    private static InterviewMessageItemResponse toResponse(InterviewMessageView message) {
        return new InterviewMessageItemResponse(
            message.id(),
            message.role(),
            message.content(),
            message.seqNum(),
            message.createdAt(),
            message.score(),
            message.hint(),
            message.assessmentStatus(),
            message.assessmentError()
        );
    }
}
