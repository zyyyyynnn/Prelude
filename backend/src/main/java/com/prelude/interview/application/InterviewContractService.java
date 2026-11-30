package com.prelude.interview.application;

import com.prelude.assets.api.AttachmentSnapshot;
import com.prelude.interview.application.repository.InterviewContractRepository;
import com.prelude.interview.domain.InterviewContract;
import com.prelude.interview.domain.InterviewSession;
import com.prelude.llm.api.ModelExecutionPort.FrozenModelConfiguration;
import com.prelude.llm.api.PromptRegistry;
import com.prelude.position.api.port.PositionCatalogPort.PositionSnapshot;
import com.prelude.resume.api.port.ResumeProjection;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;

@Service
@RequiredArgsConstructor
public class InterviewContractService {

    private final InterviewContractRepository contractRepository;
    private final ObjectMapper objectMapper;
    private final PromptRegistry promptRegistry;

    public InterviewContract freeze(
        InterviewSession session,
        ResumeProjection resume,
        PositionSnapshot position,
        String jdText,
        List<AttachmentSnapshot> attachments,
        FrozenModelConfiguration modelConfiguration
    ) {
        List<String> documents = InterviewRetrievalDocuments.from(resume, jdText, attachments);
        Map<String, Object> capabilityVersions = new LinkedHashMap<>();
        capabilityVersions.put("modelCatalog", modelConfiguration.capabilityVersion());
        capabilityVersions.put("chatPrompt", InterviewContractVersions.CHAT_PROMPT);
        capabilityVersions.put("judgePrompt", InterviewContractVersions.JUDGE_PROMPT);
        capabilityVersions.put("reportPrompt", InterviewContractVersions.REPORT_PROMPT);
        capabilityVersions.put("summaryPrompt", InterviewContractVersions.SUMMARY_PROMPT);
        Map<String, Object> rubric = new LinkedHashMap<>();
        rubric.put("scoreMin", 1);
        rubric.put("scoreMax", 10);
        rubric.put("hintMaxLength", 255);

        InterviewContract contract = new InterviewContract();
        contract.setAccountId(session.getAccountId());
        contract.setSessionId(session.getId());
        contract.setResumeId(resume.resumeId());
        contract.setPositionId(position.id());
        contract.setTargetPosition(position.name());
        contract.setJdText(jdText);
        contract.setModelExecutionSnapshotId(session.getModelExecutionSnapshotId());
        contract.setModel(modelConfiguration.model());
        contract.setReasoningLevel(modelConfiguration.reasoningLevel());
        contract.setWorkflowVersion(InterviewContractVersions.WORKFLOW);
        contract.setCapabilityVersionsJson(writeJson(capabilityVersions));
        contract.setRubricJson(writeJson(rubric));
        contract.setContextSnapshotId(UUID.randomUUID().toString());
        Map<String, Object> promptSnapshot = Map.of(
            "chat", position.systemPrompt(),
            "judge", promptRegistry.load(InterviewContractVersions.JUDGE_PROMPT),
            "report", promptRegistry.load(InterviewContractVersions.REPORT_PROMPT),
            "summary", promptRegistry.load(InterviewContractVersions.SUMMARY_PROMPT)
        );
        contract.setContextSnapshotJson(writeJson(Map.of(
            "documents", documents,
            "prompts", promptSnapshot
        )));
        contract.setFrozenAt(LocalDateTime.now());
        if (contractRepository.add(contract) != 1) {
            throw new IllegalStateException("Failed to freeze interview contract for session " + session.getId());
        }
        return contract;
    }

    public InterviewDomainDetails.Contract view(Long sessionId) {
        InterviewContract contract = requireContract(sessionId);
        return new InterviewDomainDetails.Contract(
            contract.getId(),
            contract.getModelExecutionSnapshotId(),
            contract.getTargetPosition(),
            contract.getModel(),
            contract.getReasoningLevel(),
            contract.getWorkflowVersion(),
            Map.copyOf(readMap(contract.getCapabilityVersionsJson(), "capability versions")),
            Map.copyOf(readMap(contract.getRubricJson(), "rubric")),
            contract.getContextSnapshotId(),
            contract.getExecutionRunId(),
            contract.getFrozenAt()
        );
    }

    public InterviewExecutionContract execution(Long sessionId) {
        InterviewContract contract = requireContract(sessionId);
        Map<String, Object> versions = readMap(contract.getCapabilityVersionsJson(), "capability versions");
        Map<String, Object> rubric = readMap(contract.getRubricJson(), "rubric");
        Map<String, Object> prompts = readPromptSnapshot(contract);
        if (contract.getModelExecutionSnapshotId() == null) {
            throw new IllegalStateException("Stored interview contract has no model execution snapshot");
        }
        return new InterviewExecutionContract(
            contract.getModelExecutionSnapshotId(),
            requiredText(contract.getTargetPosition(), "target position"),
            requiredText(contract.getWorkflowVersion(), "workflow version"),
            requiredText(versions.get("chatPrompt"), "chat prompt version"),
            requiredText(versions.get("judgePrompt"), "judge prompt version"),
            requiredText(versions.get("reportPrompt"), "report prompt version"),
            requiredText(versions.get("summaryPrompt"), "summary prompt version"),
            requiredText(prompts.get("chat"), "chat prompt"),
            requiredText(prompts.get("judge"), "judge prompt"),
            requiredText(prompts.get("report"), "report prompt"),
            requiredText(prompts.get("summary"), "summary prompt"),
            requiredInt(rubric.get("scoreMin"), "minimum score"),
            requiredInt(rubric.get("scoreMax"), "maximum score"),
            requiredInt(rubric.get("hintMaxLength"), "maximum hint length")
        );
    }

    public List<String> contextDocuments(Long sessionId) {
        InterviewContract contract = requireContract(sessionId);
        try {
            var root = objectMapper.readTree(contract.getContextSnapshotJson());
            var documents = root.path("documents");
            if (!documents.isArray()) {
                throw new IllegalStateException("Stored interview context snapshot is invalid");
            }
            List<String> result = new java.util.ArrayList<>();
            for (var document : documents) {
                if (!document.isNull() && !document.asText().isBlank()) {
                    result.add(document.asText());
                }
            }
            return List.copyOf(result);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Stored interview context snapshot is invalid", exception);
        }
    }

    private InterviewContract requireContract(Long sessionId) {
        InterviewContract contract = contractRepository.findBySessionId(sessionId);
        if (contract == null) {
            throw new IllegalStateException("Interview session has no frozen contract: " + sessionId);
        }
        return contract;
    }

    private Map<String, Object> readPromptSnapshot(InterviewContract contract) {
        try {
            var prompts = objectMapper.readTree(contract.getContextSnapshotJson()).path("prompts");
            if (!prompts.isObject()) {
                throw new IllegalStateException("Stored interview prompt snapshot is invalid");
            }
            return objectMapper.convertValue(prompts, new TypeReference<Map<String, Object>>() {
            });
        } catch (JacksonException exception) {
            throw new IllegalStateException("Stored interview prompt snapshot is invalid", exception);
        }
    }

    private Map<String, Object> readMap(String json, String label) {
        try {
            Map<String, Object> value = objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {
            });
            if (value == null) {
                throw new IllegalStateException("Stored interview " + label + " is invalid");
            }
            return value;
        } catch (JacksonException exception) {
            throw new IllegalStateException("Stored interview " + label + " is invalid", exception);
        }
    }

    private String requiredText(Object value, String label) {
        if (!(value instanceof String text) || text.isBlank()) {
            throw new IllegalStateException("Stored interview contract has no " + label);
        }
        return text;
    }

    private int requiredInt(Object value, String label) {
        if (!(value instanceof Number number)) {
            throw new IllegalStateException("Stored interview contract has no " + label);
        }
        return number.intValue();
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Failed to serialize interview contract", exception);
        }
    }
}
