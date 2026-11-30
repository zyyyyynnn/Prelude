package com.prelude.artifact.application;

import tools.jackson.databind.ObjectMapper;
import com.prelude.artifact.domain.InterviewReportDraft;
import com.prelude.artifact.domain.StructuredInterviewReport;
import com.prelude.artifact.domain.ScoreHistory;
import com.prelude.artifact.domain.AccountWeakness;
import com.prelude.interview.api.port.InterviewAssessmentSnapshot;
import com.prelude.interview.api.port.InterviewExecutionSnapshot;
import com.prelude.interview.api.port.InterviewMessageSnapshot;
import com.prelude.interview.api.port.InterviewReportPort;
import com.prelude.interview.api.port.InterviewSessionSnapshot;
import com.prelude.interview.integration.InterviewSessionStatus;
import com.prelude.interview.api.port.InterviewStageSnapshot;
import com.prelude.artifact.domain.InterviewReportAssembler;
import com.prelude.artifact.domain.ReportParser;
import com.prelude.llm.api.ModelExecutionPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GenerateInterviewReport {

    private final ObjectMapper objectMapper;
    private final InterviewReportPort interviewReportPort;
    private final ModelExecutionPort llmPort;
    private final ReportParser interviewReportParser;
    private final InterviewReportAssembler interviewReportAssembler;

    public GenerationResult execute(Long sessionId, Long accountId) {
        try {

            log.info("Processing report generation for session {} and account {}", sessionId, accountId);
            InterviewSessionSnapshot session = interviewReportPort.findSession(sessionId);
            if (session == null) {
                throw new IllegalStateException("Interview session does not exist: " + sessionId);
            }
            InterviewSessionStatus status = InterviewSessionStatus.fromWire(session.status());
            if (status == InterviewSessionStatus.FINISHED
                && session.summaryReport() != null && !session.summaryReport().isBlank()) {
                log.info("Session {} already has a completed report; treating delivery as idempotent", sessionId);
                return new GenerationResult(
                    Outcome.SKIPPED, session.summaryReport(), null, List.of());
            }
            if (status != InterviewSessionStatus.GENERATING) {
                throw new IllegalStateException(
                    "Report job requires a generating interview session; session=" + sessionId
                        + ", status=" + session.status());
            }

            InterviewExecutionSnapshot execution = interviewReportPort.findExecutionContract(sessionId);
            if (execution == null) {
                throw new IllegalStateException("Interview session has no frozen execution contract: " + sessionId);
            }
            List<InterviewMessageSnapshot> messages = InterviewMessageSnapshot.effectiveMessages(
                interviewReportPort.listMessages(sessionId));
            List<InterviewAssessmentSnapshot> assessments = assessmentsForEffectiveMessages(
                interviewReportPort.listAssessments(sessionId), messages);
            List<InterviewAssessmentSnapshot> scoredAssessments = effectiveScoredAssessments(assessments);
            String prompt = buildFinishPrompt(execution, messages, scoredAssessments, assessments);
            ModelExecutionPort.CompletionResult reportCompletion = llmPort.complete(
                new ModelExecutionPort.ModelExecutionRequest(
                    execution.modelExecutionSnapshotId(),
                    "report",
                    execution.reportPromptId(),
                    ModelExecutionPort.ResponseMode.JSON_OBJECT,
                    List.of(
                        new ModelExecutionPort.Message("system", execution.reportPrompt()),
                        new ModelExecutionPort.Message("user", prompt)
                    ),
                    List.of(),
                    List.of()
                ));

            InterviewReportDraft reportDraft = interviewReportParser.parseDraft(reportCompletion.content());
            ScoreHistory scoreHistory = scoredAssessments.isEmpty() ? null : scoreHistory(session, reportDraft);
            List<AccountWeakness> weaknesses = extractWeaknessesBestEffort(session, execution, reportDraft.reportMarkdown());
            List<InterviewStageSnapshot> stages = interviewReportPort.listStages(sessionId);
            StructuredInterviewReport structuredReport = interviewReportAssembler.assemble(
                reportDraft, stages, applyAssessmentEvidence(messages, assessments), weaknesses
            );
            String reportJson = objectMapper.writeValueAsString(structuredReport);

            log.info("Successfully prepared report generation for session {}", sessionId);
            return new GenerationResult(Outcome.GENERATED, reportJson, scoreHistory, weaknesses);
        } catch (Exception e) {
            throw new ReportGenerationException(sessionId, e);
        }
    }

    private String buildFinishPrompt(
        InterviewExecutionSnapshot execution,
        List<InterviewMessageSnapshot> messages,
        List<InterviewAssessmentSnapshot> scoredAssessments,
        List<InterviewAssessmentSnapshot> assessments
    ) {
        StringBuilder builder = new StringBuilder();
        builder.append("请根据以下模拟面试记录生成结构化 JSON 评估结果。目标岗位：")
            .append(execution.targetPosition())
            .append("""

                reportMarkdown 字段中的 Markdown 报告必须包含以下固定字段：
                技术能力：X/10
                表达清晰度：X/10
                逻辑思维：X/10

                并继续输出以下内容：
                1. 三维评分解释
                2. 核心优势总结
                3. 改进建议（3条）
                4. 总结结论

                面试记录：
                """);
        for (InterviewMessageSnapshot message : messages) {
            if (!"system".equals(message.role())) {
                builder.append(message.role()).append(": ").append(message.content()).append("\n");
            }
        }
        builder.append("\n已确认的回答评分证据（仅这些评分参与均分与趋势）：\n");
        for (InterviewAssessmentSnapshot assessment : scoredAssessments) {
            builder.append("- messageId=").append(assessment.userMessageId())
                .append(", status=").append(assessment.status())
                .append(", score=").append(assessment.score());
            if (assessment.hint() != null && !assessment.hint().isBlank()) {
                builder.append(", hint=").append(assessment.hint());
            }
            builder.append("\n");
        }
        builder.append("\n未计入评分的回答：\n");
        for (InterviewAssessmentSnapshot assessment : assessments) {
            if ("SCORED".equals(assessment.status()) || "SUPERSEDED".equals(assessment.status())) {
                continue;
            }
            builder.append("- messageId=").append(assessment.userMessageId())
                .append(", status=").append(assessment.status());
            if (assessment.error() != null && !assessment.error().isBlank()) {
                builder.append(", error=").append(assessment.error());
            }
            builder.append("\n");
        }
        return builder.toString();
    }

    private List<InterviewAssessmentSnapshot> assessmentsForEffectiveMessages(
        List<InterviewAssessmentSnapshot> assessments,
        List<InterviewMessageSnapshot> messages
    ) {
        Set<Long> userMessageIds = messages.stream()
            .filter(message -> "user".equals(message.role()))
            .map(InterviewMessageSnapshot::id)
            .collect(Collectors.toSet());
        return assessments.stream()
            .filter(assessment -> userMessageIds.contains(assessment.userMessageId()))
            .toList();
    }

    private List<InterviewAssessmentSnapshot> effectiveScoredAssessments(
        List<InterviewAssessmentSnapshot> assessments
    ) {
        return assessments.stream()
            .filter(assessment -> "SCORED".equals(assessment.status()) && assessment.score() != null)
            .toList();
    }

    private List<InterviewMessageSnapshot> applyAssessmentEvidence(
        List<InterviewMessageSnapshot> messages,
        List<InterviewAssessmentSnapshot> assessments
    ) {
        Map<Long, InterviewAssessmentSnapshot> byMessage = new LinkedHashMap<>();
        for (InterviewAssessmentSnapshot assessment : assessments) {
            byMessage.put(assessment.userMessageId(), assessment);
        }
        return messages.stream()
            .map(message -> {
                if (!"user".equals(message.role())) {
                    return message;
                }
                InterviewAssessmentSnapshot assessment = byMessage.get(message.id());
                boolean scored = assessment != null
                    && "SCORED".equals(assessment.status()) && assessment.score() != null;
                return new InterviewMessageSnapshot(
                    message.id(),
                    message.sessionId(),
                    message.role(),
                    message.content(),
                    message.seqNum(),
                    scored ? assessment.score() : null,
                    scored ? assessment.hint() : null,
                    assessment == null ? null : assessment.status(),
                    assessment == null ? null : assessment.error(),
                    message.supersededByMessageId(),
                    message.replyToMessageId(),
                    message.createdAt()
                );
            })
            .toList();
    }

    private ScoreHistory scoreHistory(InterviewSessionSnapshot session, InterviewReportDraft report) {
        ScoreHistory score = new ScoreHistory();
        score.setAccountId(session.accountId());
        score.setSessionId(session.id());
        score.setTechnicalScore(report.scores().technical());
        score.setExpressionScore(report.scores().expression());
        score.setLogicScore(report.scores().logic());
        return score;
    }

    private List<AccountWeakness> extractWeaknessesBestEffort(
        InterviewSessionSnapshot session,
        InterviewExecutionSnapshot execution,
        String report
    ) {
        try {
            return extractWeaknesses(session, execution, report);
        } catch (Exception exception) {
            log.warn("Failed to extract weaknesses for session {}", session.id(), exception);
            return List.of();
        }
    }

    private List<AccountWeakness> extractWeaknesses(
        InterviewSessionSnapshot session,
        InterviewExecutionSnapshot execution,
        String report
    ) throws Exception {
        ModelExecutionPort.CompletionResult weaknessCompletion = llmPort.complete(
            new ModelExecutionPort.ModelExecutionRequest(
                execution.modelExecutionSnapshotId(),
                "weaknesses",
                execution.reportPromptId(),
                ModelExecutionPort.ResponseMode.JSON_ARRAY,
                List.of(
                    new ModelExecutionPort.Message("system", """
                        你是面试分析助手。请只输出严格 JSON 数组，不要输出 Markdown。
                        每个元素必须包含 category 和 description 两个字段。
                        示例：[{"category":"JVM 内存模型","description":"对堆、栈和 GC 场景回答不完整"}]
                        """),
                    new ModelExecutionPort.Message("user", "请从以下面试报告中提取 1 到 5 个候选人的薄弱点：\n" + report)
                ),
                List.of(),
                List.of()
            ));
        List<WeaknessExtractionItem> items =
            interviewReportParser.parseItems(weaknessCompletion.content(), WeaknessExtractionItem.class);
        ArrayList<AccountWeakness> weaknesses = new ArrayList<>();
        for (WeaknessExtractionItem item : items) {
            if (item.category() == null || item.category().isBlank() || item.description() == null || item.description().isBlank()) {
                continue;
            }
            AccountWeakness weakness = new AccountWeakness();
            weakness.setAccountId(session.accountId());
            weakness.setSessionId(session.id());
            weakness.setCategory(item.category().trim());
            weakness.setDescription(item.description().trim());
            weaknesses.add(weakness);
        }
        return weaknesses;
    }

    private record WeaknessExtractionItem(String category, String description) {}

    public enum Outcome {
        GENERATED,
        SKIPPED
    }

    public record GenerationResult(
        Outcome outcome,
        String reportJson,
        ScoreHistory scoreHistory,
        List<AccountWeakness> weaknesses
    ) {
        public GenerationResult {
            weaknesses = weaknesses == null ? List.of() : List.copyOf(weaknesses);
        }
    }

    public static class ReportGenerationException extends RuntimeException {
        public ReportGenerationException(Long sessionId, Throwable cause) {
            super("Report generation failed for session " + sessionId + ": " + cause.getMessage(), cause);
        }
    }
}
