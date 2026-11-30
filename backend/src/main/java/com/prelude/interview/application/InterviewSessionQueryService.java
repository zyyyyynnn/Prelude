package com.prelude.interview.application;

import com.prelude.assets.api.AttachmentContextPort;
import com.prelude.interview.domain.InterviewMessage;
import com.prelude.interview.domain.InterviewSession;
import com.prelude.interview.domain.InterviewStage;
import com.prelude.interview.application.repository.InterviewAssessmentRepository;
import com.prelude.interview.application.repository.InterviewMessageRepository;
import com.prelude.interview.application.repository.InterviewSessionRepository;
import com.prelude.interview.application.repository.InterviewTurnRepository;
import com.prelude.interview.domain.InterviewAssessment;
import com.prelude.interview.domain.InterviewTurn;
import com.prelude.llm.api.ModelExecutionPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class InterviewSessionQueryService {

    private final InterviewSessionRepository interviewSessionRepository;
    private final InterviewMessageRepository interviewMessageRepository;
    private final InterviewStageManager interviewStageManager;
    private final InterviewResponseAssembler interviewResponseAssembler;
    private final InterviewSessionAccess sessionAccess;
    private final AttachmentContextPort attachmentContextPort;
    private final ModelExecutionPort llmPort;
    private final InterviewContractService interviewContractService;
    private final InterviewTurnRepository interviewTurnRepository;
    private final InterviewAssessmentRepository interviewAssessmentRepository;

    public List<InterviewSessionSummary> listCurrentUserSessions() {
        return interviewSessionRepository.listByUser(sessionAccess.currentAccountId())
            .stream()
            .map(session -> interviewResponseAssembler.toSessionItem(
                session, interviewStageManager.currentStageName(session.getId())))
            .toList();
    }

    public InterviewSessionDetails getSessionMessages(Long sessionId) {
        InterviewSession session = sessionAccess.requireOwned(sessionId, sessionAccess.currentAccountId());
        List<InterviewStage> stages = interviewStageManager.listStages(sessionId);
        List<InterviewMessage> messages = interviewMessageRepository.listBySession(sessionId);
        ModelExecutionPort.FrozenModelConfiguration modelConfiguration = llmPort.frozenConfiguration(
            session.getAccountId(), session.getModelExecutionSnapshotId());
        List<InterviewAttachmentView> attachments = attachmentContextPort
            .list(session.getAccountId(), "interview", sessionId)
            .stream()
            .map(item -> new InterviewAttachmentView(
                item.id(), item.fileName(), item.mediaType(), item.size(), item.image()))
            .toList();
        return interviewResponseAssembler.toMessagesResponse(
            session, stages, messages, modelConfiguration, attachments);
    }

    public InterviewDomainDetails getSessionDomain(Long sessionId) {
        sessionAccess.requireOwned(sessionId, sessionAccess.currentAccountId());
        return new InterviewDomainDetails(
            sessionId,
            interviewContractService.view(sessionId),
            interviewTurnRepository.listBySessionId(sessionId).stream()
                .map(this::toTurnView)
                .toList(),
            interviewAssessmentRepository.listBySessionId(sessionId).stream()
                .map(this::toAssessmentView)
                .toList()
        );
    }

    private InterviewDomainDetails.Turn toTurnView(InterviewTurn turn) {
        return new InterviewDomainDetails.Turn(
            turn.getId(),
            turn.getUserMessageId(),
            turn.getAssistantMessageId(),
            turn.getStatus().name(),
            turn.getError(),
            turn.getStartedAt(),
            turn.getCompletedAt()
        );
    }

    private InterviewDomainDetails.Assessment toAssessmentView(InterviewAssessment assessment) {
        return new InterviewDomainDetails.Assessment(
            assessment.getId(),
            assessment.getTurnId(),
            assessment.getUserMessageId(),
            assessment.getStatus().name(),
            assessment.getScore(),
            assessment.getHint(),
            assessment.getError(),
            assessment.getAssessedAt()
        );
    }
}
