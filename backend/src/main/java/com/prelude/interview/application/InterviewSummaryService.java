package com.prelude.interview.application;

import com.prelude.interview.domain.InterviewMessage;
import com.prelude.interview.domain.InterviewSession;
import com.prelude.interview.application.repository.InterviewMessageRepository;
import com.prelude.interview.application.repository.InterviewSessionRepository;
import com.prelude.interview.integration.InterviewSessionStatus;
import com.prelude.llm.api.ModelExecutionPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;

@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewSummaryService {

    private static final String ROLE_SYSTEM = "system";

    private final InterviewSessionRepository interviewSessionRepository;
    private final InterviewMessageRepository interviewMessageRepository;
    private final ModelExecutionPort llmPort;
    private final InterviewContractService interviewContractService;
    @Qualifier("sseTaskExecutor")
    private final Executor sseTaskExecutor;
    private final PlatformTransactionManager transactionManager;

    public void triggerAsyncSummarizeIfNeeded(InterviewSession session) {
        List<InterviewMessage> dialogMsgs = dialogMessages(session.getId());
        int rounds = dialogMsgs.size() / 2;
        if (rounds < 15 || (rounds - 10) % 5 != 0) {
            return;
        }
        int summaryRounds = rounds - 7;
        int msgEndIndex = summaryRounds * 2;
        List<InterviewMessage> messagesToSummarize = dialogMsgs.subList(0, msgEndIndex);
        List<Long> lineage = messagesToSummarize.stream().map(InterviewMessage::getId).toList();
        String expectedSummary = session.getSummary();

        sseTaskExecutor.execute(() -> {
            try {
                String newSummary = buildSummary(session, messagesToSummarize);
                new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                    commitSummaryIfCurrent(session.getId(), newSummary, lineage, expectedSummary));
            } catch (Exception exception) {
                log.error("Failed to generate sliding window memory summary for session {}", session.getId(), exception);
            }
        });
    }

    private void commitSummaryIfCurrent(
        Long sessionId, String newSummary, List<Long> expectedLineage, String expectedSummary
    ) {
        if (interviewSessionRepository.lockAppendOrder(sessionId) != InterviewSessionStatus.ONGOING) {
            return;
        }
        InterviewSession current = interviewSessionRepository.selectById(sessionId);
        if (current == null || !java.util.Objects.equals(current.getSummary(), expectedSummary)) {
            return;
        }
        List<InterviewMessage> currentDialog = dialogMessages(sessionId);
        if (currentDialog.size() < expectedLineage.size()) {
            return;
        }
        List<Long> currentLineage = currentDialog.subList(0, expectedLineage.size()).stream()
            .map(InterviewMessage::getId)
            .toList();
        if (!expectedLineage.equals(currentLineage)) {
            return;
        }
        current.setSummary(newSummary);
        interviewSessionRepository.updateSummary(sessionId, newSummary);
        log.info("Successfully updated sliding window memory summary for session {}", sessionId);
    }

    private String buildSummary(InterviewSession session, List<InterviewMessage> messagesToSummarize) {
        StringBuilder builder = new StringBuilder();
        for (InterviewMessage message : messagesToSummarize) {
            builder.append(message.getRole()).append(": ").append(message.getContent()).append("\n");
        }
        String existingSummary = session.getSummary();
        String prompt = "请对以下模拟面试记录进行简明扼要的摘要总结。要求：保留候选人的核心技术栈、项目细节及表现评估，并进行严格的个人隐私数据脱敏（严禁包含手机号、邮箱、身份证等隐私信息）。以第三人称陈述，字数控制在 200 字以内。\n" +
            "已有摘要历史：" + (existingSummary != null ? existingSummary : "无") + "\n" +
            "新增面试记录：\n" + builder;

        InterviewExecutionContract execution = interviewContractService.execution(session.getId());
        ModelExecutionPort.CompletionResult completion = llmPort.complete(
            new ModelExecutionPort.ModelExecutionRequest(
                execution.modelExecutionSnapshotId(),
                "summary",
                execution.summaryPromptId(),
                ModelExecutionPort.ResponseMode.PLAIN_TEXT,
                List.of(
                    new ModelExecutionPort.Message("system", execution.summaryPrompt()),
                    new ModelExecutionPort.Message("user", prompt)
                ),
                List.of(),
                List.of()
            ));
        return completion.content();
    }

    private List<InterviewMessage> dialogMessages(Long sessionId) {
        List<InterviewMessage> allMessages = InterviewMessage.effectiveMessages(
            interviewMessageRepository.listBySession(sessionId));
        List<InterviewMessage> dialogMsgs = new ArrayList<>();
        for (InterviewMessage message : allMessages) {
            if (!ROLE_SYSTEM.equals(message.getRole())) {
                dialogMsgs.add(message);
            }
        }
        return dialogMsgs;
    }
}
