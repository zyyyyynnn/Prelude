package com.prelude.interview.application;

import com.prelude.assets.api.AssetRef;
import com.prelude.assets.api.AttachmentSnapshot;
import com.prelude.interview.application.repository.InterviewContractRepository;
import com.prelude.interview.domain.InterviewContract;
import com.prelude.interview.domain.InterviewSession;
import com.prelude.llm.api.ModelExecutionPort.FrozenModelConfiguration;
import com.prelude.llm.api.PromptRegistry;
import com.prelude.position.api.port.PositionCatalogPort.PositionSnapshot;
import com.prelude.resume.api.port.ResumeProjection;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InterviewContractServiceTest {

    private final InterviewContractRepository contracts = mock(InterviewContractRepository.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PromptRegistry prompts = mock(PromptRegistry.class);
    private final InterviewContractService service = new InterviewContractService(contracts, objectMapper, prompts);

    @Test
    void freezesContextModelAndPromptVersionsBeforeExecution() {
        when(prompts.load(InterviewContractVersions.JUDGE_PROMPT)).thenReturn("judge prompt");
        when(prompts.load(InterviewContractVersions.REPORT_PROMPT)).thenReturn("report prompt");
        when(prompts.load(InterviewContractVersions.SUMMARY_PROMPT)).thenReturn("summary prompt");
        when(contracts.add(any())).thenAnswer(invocation -> {
            ((InterviewContract) invocation.getArgument(0)).setId(17L);
            return 1;
        });
        InterviewSession session = new InterviewSession();
        session.setId(41L);
        session.setAccountId(7L);
        session.setModelExecutionSnapshotId(99L);
        ResumeProjection resume = new ResumeProjection(
            3L, 7L, "resume.pdf", "resume text", List.of(), List.of());
        PositionSnapshot position = new PositionSnapshot(5L, "Java 后端", "system prompt");
        List<AttachmentSnapshot> attachments = List.of(
            new AttachmentSnapshot(8L, "notes.txt", "text/plain", 5L, false, "notes", new AssetRef(100L)));

        InterviewContract frozen = service.freeze(
            session, resume, position, "jd text", attachments,
            new FrozenModelConfiguration("deepseek-v4-pro", "HIGH", "catalog-1"));

        ArgumentCaptor<InterviewContract> captor = ArgumentCaptor.forClass(InterviewContract.class);
        verify(contracts).add(captor.capture());
        InterviewContract persisted = captor.getValue();
        assertThat(persisted.getId()).isEqualTo(17L);
        assertThat(persisted.getAccountId()).isEqualTo(7L);
        assertThat(persisted.getSessionId()).isEqualTo(41L);
        assertThat(persisted.getModelExecutionSnapshotId()).isEqualTo(99L);
        assertThat(persisted.getWorkflowVersion()).isEqualTo(InterviewContractVersions.WORKFLOW);
        assertThat(persisted.getContextSnapshotId()).isNotBlank();
        assertThat(persisted.getFrozenAt()).isNotNull();
        assertThat(persisted.getExecutionRunId()).isNull();
        assertThat(readVersions(persisted.getCapabilityVersionsJson()))
            .containsEntry("modelCatalog", "catalog-1")
            .containsEntry("chatPrompt", InterviewContractVersions.CHAT_PROMPT);
        assertThat(objectMapper.readTree(persisted.getContextSnapshotJson()).path("documents"))
            .isEqualTo(objectMapper.readTree("[\"resume text\",\"jd text\",\"notes\"]"));
        assertThat(objectMapper.readTree(persisted.getContextSnapshotJson()).path("prompts"))
            .isEqualTo(objectMapper.readTree("""
                {"chat":"system prompt","judge":"judge prompt","report":"report prompt","summary":"summary prompt"}
                """));
    }

    @Test
    void executionUsesTheStoredModelPromptVersionsAndRubric() {
        InterviewContract contract = new InterviewContract();
        contract.setModelExecutionSnapshotId(99L);
        contract.setTargetPosition("Java 后端");
        contract.setWorkflowVersion("interview-chat");
        contract.setCapabilityVersionsJson("""
            {"chatPrompt":"chat-v1","judgePrompt":"judge-v1","reportPrompt":"report-v1","summaryPrompt":"summary-v1"}
            """);
        contract.setRubricJson("""
            {"scoreMin":2,"scoreMax":9,"hintMaxLength":180}
            """);
        contract.setContextSnapshotJson("""
            {"documents":[],"prompts":{"chat":"chat body","judge":"judge body","report":"report body","summary":"summary body"}}
            """);
        when(contracts.findBySessionId(41L)).thenReturn(contract);

        assertThat(service.execution(41L)).isEqualTo(new InterviewExecutionContract(
            99L, "Java 后端", "interview-chat", "chat-v1", "judge-v1", "report-v1", "summary-v1",
            "chat body", "judge body", "report body", "summary body", 2, 9, 180));
    }

    private Map<String, String> readVersions(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, String>>() {
            });
        } catch (Exception exception) {
            throw new AssertionError(exception);
        }
    }
}
