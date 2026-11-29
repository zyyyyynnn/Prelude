package com.prelude.interview.application;

import com.prelude.interview.domain.InterviewMessage;
import com.prelude.interview.domain.InterviewSession;
import com.prelude.interview.application.port.InterviewContextPort;
import com.prelude.interview.application.repository.InterviewMessageRepository;
import com.prelude.interview.application.repository.InterviewSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class InterviewContextService implements InterviewContextPort {

    private static final String ROLE_SYSTEM = "system";
    private static final String ROLE_USER = "user";

    private final InterviewSessionRepository interviewSessionRepository;
    private final InterviewMessageRepository interviewMessageRepository;
    private final InterviewStageManager interviewStageManager;
    private final InterviewContractService interviewContractService;

    @Override
    public List<Map<String, String>> buildContextMessages(Long sessionId) {
        InterviewSession session = interviewSessionRepository.selectById(sessionId);
        List<InterviewMessage> allMessages = listMessages(sessionId);
        List<InterviewMessage> effectiveMessages = InterviewMessage.effectiveMessages(allMessages);
        List<InterviewMessage> systemMsgs = new ArrayList<>();
        List<InterviewMessage> dialogMsgs = new ArrayList<>();

        for (InterviewMessage message : effectiveMessages) {
            if (ROLE_SYSTEM.equals(message.getRole())) {
                systemMsgs.add(message);
            } else {
                dialogMsgs.add(message);
            }
        }

        String latestUserMsg = latestUserMessage(effectiveMessages);
        if (latestUserMsg.isEmpty() && session != null) {
            latestUserMsg = session.getTargetPosition();
        }

        String ragSystemPrompt = buildRagSystemPrompt(session, latestUserMsg);
        String summary = session != null ? session.getSummary() : null;
        if (summary != null && !summary.isBlank()) {
            return buildSummaryWindow(systemMsgs, dialogMsgs, ragSystemPrompt, summary);
        }
        return buildRecentWindow(systemMsgs, dialogMsgs, ragSystemPrompt);
    }

    @Override
    public List<Map<String, String>> buildAutoStartMessages(InterviewSession session) {
        List<Map<String, String>> messages = new ArrayList<>(buildContextMessages(session.getId()));
        StringBuilder userPrompt = new StringBuilder();
        userPrompt.append("请作为模拟面试官主动发起第一问。")
            .append("目标岗位：").append(session.getTargetPosition()).append("。")
            .append("当前阶段：").append(currentStageName(session.getId())).append("。");
        String context = String.join("\n", interviewContractService.contextDocuments(session.getId()));
        if (!context.isBlank()) {
            userPrompt.append("以下是冻结的候选人上下文，请基于它发问：\n")
                .append(limitText(context, 1800));
        }
        userPrompt.append("\n要求：只输出第一条面试问题，不要附加解释。");
        messages.add(Map.of("role", ROLE_USER, "content", userPrompt.toString()));
        return messages;
    }

    private List<Map<String, String>> buildSummaryWindow(
        List<InterviewMessage> systemMsgs,
        List<InterviewMessage> dialogMsgs,
        String ragSystemPrompt,
        String summary
    ) {
        List<Map<String, String>> messages = new ArrayList<>();
        for (InterviewMessage sysMsg : systemMsgs) {
            messages.add(Map.of("role", ROLE_SYSTEM, "content", sysMsg.getContent()));
        }
        if (!ragSystemPrompt.isEmpty()) {
            messages.add(Map.of("role", ROLE_SYSTEM, "content", ragSystemPrompt));
        }
        messages.add(Map.of("role", ROLE_SYSTEM, "content", "以下是此前面试对话的摘要总结（已对涉及手机号、邮箱、身份证等用户隐私数据做严格脱敏处理）：\n" + summary));
        int lastCount = Math.min(dialogMsgs.size(), 8);
        List<InterviewMessage> recentDialogs = dialogMsgs.subList(dialogMsgs.size() - lastCount, dialogMsgs.size());
        for (InterviewMessage message : recentDialogs) {
            messages.add(Map.of("role", message.getRole(), "content", message.getContent()));
        }
        return messages;
    }

    private List<Map<String, String>> buildRecentWindow(
        List<InterviewMessage> systemMsgs,
        List<InterviewMessage> dialogMsgs,
        String ragSystemPrompt
    ) {
        List<InterviewMessage> finalMessages = new ArrayList<>();
        if (!systemMsgs.isEmpty()) {
            finalMessages.add(systemMsgs.get(0));
        }
        if (!ragSystemPrompt.isEmpty()) {
            InterviewMessage ragMsg = new InterviewMessage();
            ragMsg.setRole(ROLE_SYSTEM);
            ragMsg.setContent(ragSystemPrompt);
            finalMessages.add(ragMsg);
        }
        for (int i = 1; i < systemMsgs.size(); i++) {
            finalMessages.add(systemMsgs.get(i));
        }

        int maxDialogs = 12;
        List<InterviewMessage> trimmedDialogs = dialogMsgs;
        if (dialogMsgs.size() > maxDialogs) {
            trimmedDialogs = new ArrayList<>(dialogMsgs.subList(dialogMsgs.size() - maxDialogs, dialogMsgs.size()));
        }
        finalMessages.addAll(trimmedDialogs);

        return finalMessages.stream()
            .map(message -> Map.of("role", message.getRole(), "content", message.getContent()))
            .toList();
    }

    private String latestUserMessage(List<InterviewMessage> messages) {
        for (int i = messages.size() - 1; i >= 0; i--) {
            InterviewMessage message = messages.get(i);
            if (ROLE_USER.equals(message.getRole())) {
                return message.getContent();
            }
        }
        return "";
    }

    private String buildRagSystemPrompt(InterviewSession session, String latestUserMsg) {
        if (session == null || latestUserMsg.isEmpty()) {
            return "";
        }
        List<String> frozenDocuments = interviewContractService.contextDocuments(session.getId());
        if (frozenDocuments.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder("以下是本场面试冻结的简历、岗位 JD 与附件上下文：\n");
        int remaining = 8000;
        for (int i = 0; i < frozenDocuments.size() && remaining > 0; i++) {
            String document = frozenDocuments.get(i);
            if (document == null || document.isBlank()) {
                continue;
            }
            String excerpt = limitText(document, remaining);
            builder.append("[").append(i + 1).append("] ").append(excerpt).append("\n");
            remaining -= excerpt.length();
        }
        return builder.toString();
    }


    private List<InterviewMessage> listMessages(Long sessionId) {
        return interviewMessageRepository.listBySession(sessionId);
    }

    private String currentStageName(Long sessionId) {
        return interviewStageManager.currentStageName(sessionId);
    }

    private String limitText(String text, int maxLength) {
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength) + "...";
    }
}
