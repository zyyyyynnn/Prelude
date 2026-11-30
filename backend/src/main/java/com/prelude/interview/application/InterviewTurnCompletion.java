package com.prelude.interview.application;

import com.prelude.interview.domain.InterviewMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InterviewTurnCompletion {

    private final InterviewMessageService interviewMessageService;
    private final InterviewStageManager interviewStageManager;
    private final InterviewTurnService interviewTurnService;

    @Transactional(rollbackFor = Exception.class)
    public void complete(Long sessionId, String reply) {
        complete(sessionId, null, reply);
    }

    @Transactional(rollbackFor = Exception.class)
    public void complete(Long sessionId, Long userMessageId, String reply) {
        if (reply == null || reply.isBlank()) {
            if (userMessageId != null) {
                interviewTurnService.fail(userMessageId, "助手回复为空");
            }
            throw new IllegalStateException("助手回复为空");
        }
        InterviewMessage assistant = interviewMessageService.insertAssistantMessage(sessionId, reply, userMessageId);
        if (assistant == null) {
            return;
        }
        if (userMessageId != null) {
            interviewTurnService.complete(userMessageId, assistant.getId());
        }
        interviewStageManager.advanceIfReady(sessionId);
    }
}
