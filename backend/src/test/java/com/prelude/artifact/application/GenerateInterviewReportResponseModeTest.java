package com.prelude.artifact.application;

import com.prelude.artifact.infrastructure.InterviewReportParser;
import com.prelude.interview.api.port.InterviewAssessmentSnapshot;
import com.prelude.interview.api.port.InterviewExecutionSnapshot;
import com.prelude.interview.api.port.InterviewMessageSnapshot;
import com.prelude.test.ArtifactFixtures;
import com.prelude.llm.api.ModelExecutionPort;
import com.prelude.test.LlmFixtures;
import com.prelude.test.SessionFixtures;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GenerateInterviewReportResponseModeTest {

    @Test
    void reportUsesObjectSemanticsAndWeaknessExtractionUsesArraySemantics() {
        var reportPort = SessionFixtures.mockReportPort();
        var llmPort = LlmFixtures.mockResponseModePort();
        var parser = ArtifactFixtures.mockParser();
        var assembler = ArtifactFixtures.mockAssembler();
        var session = SessionFixtures.reportSession(42L, 7L, "generating", "Backend Engineer", 99L);
        when(reportPort.findSession(42L)).thenReturn(session);
        when(reportPort.findExecutionContract(42L)).thenReturn(new InterviewExecutionSnapshot(
            77L, "Frozen Backend Engineer", "interview-chat", "report-v1", "frozen report prompt"));
        when(reportPort.listMessages(42L)).thenReturn(List.of());
        when(reportPort.listAssessments(42L)).thenReturn(List.of());
        when(reportPort.listStages(42L)).thenReturn(List.of());

        GenerateInterviewReport generate = new GenerateInterviewReport(
            new ObjectMapper(), reportPort, llmPort, parser, assembler);

        GenerateInterviewReport.GenerationResult result = generate.execute(42L, 7L);
        assertThat(result.outcome()).isEqualTo(GenerateInterviewReport.Outcome.GENERATED);
        assertThat(result.reportJson()).isNotBlank();
        assertThat(result.scoreHistory()).isNull();

        ArgumentCaptor<ModelExecutionPort.ModelExecutionRequest> requests =
            ArgumentCaptor.forClass(ModelExecutionPort.ModelExecutionRequest.class);
        verify(llmPort, times(2)).complete(requests.capture());
        ModelExecutionPort.ModelExecutionRequest reportRequest = requests.getAllValues().getFirst();
        assertThat(reportRequest.snapshotId()).isEqualTo(77L);
        assertThat(reportRequest.promptId()).isEqualTo("report-v1");
        assertThat(reportRequest.messages().getFirst().content()).isEqualTo("frozen report prompt");
        assertThat(reportRequest.messages().get(1).content()).contains("Frozen Backend Engineer");

        List<ModelExecutionPort.ResponseMode> responseModes = LlmFixtures.captureResponseModes(llmPort, 2);
        assertThat(responseModes).containsExactly(
            LlmFixtures.responseModeJsonObject(),
            LlmFixtures.responseModeJsonArray()
        );
    }

    @Test
    void scoredAnswersWriteScoreHistoryEvenWhenAnotherAnswerIsUnscored() {
        GenerateInterviewReport.GenerationResult result = generateWithMessages(List.of(
            answer(1L, 2, "SCORED", 8),
            answer(2L, 4, "UNSCORED", null)
        ));

        assertThat(result.scoreHistory()).isNotNull();
    }

    @Test
    void fullyScoredAnswersWriteScoreHistory() {
        GenerateInterviewReport.GenerationResult result = generateWithMessages(List.of(
            answer(1L, 2, "SCORED", 8),
            answer(2L, 4, "SCORED", 9)
        ));

        assertThat(result.scoreHistory()).isNotNull();
    }

    @Test
    void reportProjectionTakesScoresOnlyFromEffectiveAssessments() {
        var reportPort = SessionFixtures.mockReportPort();
        var llmPort = LlmFixtures.mockResponseModePort();
        var parser = ArtifactFixtures.mockParser();
        var assembler = ArtifactFixtures.mockAssembler();
        var session = SessionFixtures.reportSession(42L, 7L, "generating", "Backend Engineer", 99L);
        InterviewMessageSnapshot scored = answer(1L, 2, "SCORED", 8);
        InterviewMessageSnapshot unscored = answer(2L, 4, "UNSCORED", 9);
        InterviewMessageSnapshot superseded = new InterviewMessageSnapshot(
            3L, 42L, "user", "old answer", 6, 9, null, "SCORED", null, 4L, null,
            LocalDateTime.now());
        when(reportPort.findSession(42L)).thenReturn(session);
        when(reportPort.listMessages(42L)).thenReturn(List.of(scored, unscored, superseded));
        when(reportPort.listAssessments(42L)).thenReturn(List.of(
            assessment(scored),
            new InterviewAssessmentSnapshot(2L, "UNSCORED", null, null, "provider unavailable"),
            assessment(superseded)));
        when(reportPort.listStages(42L)).thenReturn(List.of());

        new GenerateInterviewReport(
            new ObjectMapper(), reportPort, llmPort, parser, assembler).execute(42L, 7L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<InterviewMessageSnapshot>> messageCaptor = ArgumentCaptor.forClass(List.class);
        verify(assembler).assemble(any(), any(), messageCaptor.capture(), any());
        assertThat(messageCaptor.getValue()).extracting(InterviewMessageSnapshot::score)
            .containsExactly(8, null);
    }

    private GenerateInterviewReport.GenerationResult generateWithMessages(List<InterviewMessageSnapshot> messages) {
        var reportPort = SessionFixtures.mockReportPort();
        var llmPort = LlmFixtures.mockResponseModePort();
        var parser = ArtifactFixtures.mockParser();
        var assembler = ArtifactFixtures.mockAssembler();
        var session = SessionFixtures.reportSession(42L, 7L, "generating", "Backend Engineer", 99L);
        when(reportPort.findSession(42L)).thenReturn(session);
        when(reportPort.listMessages(42L)).thenReturn(messages);
        when(reportPort.listAssessments(42L)).thenReturn(messages.stream().map(this::assessment).toList());
        when(reportPort.listStages(42L)).thenReturn(List.of());
        return new GenerateInterviewReport(
            new ObjectMapper(), reportPort, llmPort, parser, assembler).execute(42L, 7L);
    }

    private InterviewAssessmentSnapshot assessment(InterviewMessageSnapshot message) {
        return new InterviewAssessmentSnapshot(
            message.id(), message.assessmentStatus(), message.score(), message.hint(), message.assessmentError());
    }

    private InterviewMessageSnapshot answer(Long id, int seqNum, String status, Integer score) {
        return new InterviewMessageSnapshot(
            id, 42L, "user", "answer", seqNum, score, null, status, null, null, null,
            LocalDateTime.now());
    }

    @Test
    void weaknessExtractionReadsTheFencedArrayThroughTheParser() {
        var reportPort = SessionFixtures.mockReportPort();
        var llmPort = mock(ModelExecutionPort.class);
        when(llmPort.complete(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> {
            ModelExecutionPort.ModelExecutionRequest request = invocation.getArgument(0);
            String content = request.responseMode() == ModelExecutionPort.ResponseMode.JSON_ARRAY
                ? """
                ```json
                [{"category":"JVM 内存模型","description":"对堆、栈和 GC 场景回答不完整"}]
                ```"""
                : """
                {
                  "summary": {
                    "fitAssessment": "继续投递",
                    "actionRecommendation": "补强后复试",
                    "overallRisk": "项目量化不足"
                  },
                  "scores": {"technical": 9, "expression": 7, "logic": 8},
                  "stagePerformances": [],
                  "strengths": [],
                  "trainingPlan": {"threeDay": [], "sevenDay": [], "nextInterviewFocus": []},
                  "finalAdvice": "继续训练",
                  "reportMarkdown": "原始报告"
                }""";
            return new ModelExecutionPort.CompletionResult(content, null);
        });
        var assembler = ArtifactFixtures.mockAssembler();
        var session = SessionFixtures.reportSession(42L, 7L, "generating", "Backend Engineer", 99L);
        when(reportPort.findSession(42L)).thenReturn(session);
        when(reportPort.listMessages(42L)).thenReturn(List.of());
        when(reportPort.listAssessments(42L)).thenReturn(List.of());
        when(reportPort.listStages(42L)).thenReturn(List.of());

        GenerateInterviewReport generate = new GenerateInterviewReport(
            new ObjectMapper(), reportPort, llmPort, new InterviewReportParser(new ObjectMapper()), assembler);

        GenerateInterviewReport.GenerationResult result = generate.execute(42L, 7L);
        assertThat(result.weaknesses()).singleElement()
            .satisfies(weakness -> {
                assertThat(weakness.getCategory()).isEqualTo("JVM 内存模型");
                assertThat(weakness.getDescription()).isEqualTo("对堆、栈和 GC 场景回答不完整");
            });
    }
}