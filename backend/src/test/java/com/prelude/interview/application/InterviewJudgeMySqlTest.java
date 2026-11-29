package com.prelude.interview.application;

import com.prelude.interview.application.port.JudgeOutcome;
import com.prelude.interview.application.repository.InterviewMessageRepository;
import com.prelude.interview.application.repository.InterviewSessionRepository;
import com.prelude.interview.domain.AssessmentStatus;
import com.prelude.interview.domain.InterviewMessage;
import com.prelude.interview.domain.InterviewSession;
import com.prelude.llm.ModelExecutionService;
import com.prelude.llm.api.ModelExecutionPort;
import com.prelude.llm.api.PromptIds;
import com.prelude.llm.api.PromptRegistry;
import com.prelude.test.InterviewDataFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@EnabledIfEnvironmentVariable(named = "PRELUDE_MYSQL_SMOKE", matches = "true")
@SpringBootTest(properties = {
    "prelude.interview.judge.retry.enabled=false",
    "spring.rabbitmq.listener.simple.auto-startup=false"
})
class InterviewJudgeMySqlTest {

    @MockitoBean
    private ModelExecutionService llm;

    @MockitoBean
    private PromptRegistry prompts;

    @Autowired
    private InterviewMessageRepository messages;

    @Autowired
    private InterviewSessionRepository sessions;

    @Autowired
    private InterviewJudgeService judge;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void preparePrompt() {
        when(prompts.load(PromptIds.JUDGE)).thenReturn("judge prompt");
    }

    @Test
    void recoverySelectsOnlyOldPendingUserMessagesAndUsesTheFrozenSnapshot() {
        long sessionId = prepareSession("judge-recovery");
        LocalDateTime old = LocalDateTime.now().minusMinutes(10);
        addMessage(sessionId, "assistant", "请介绍项目", 0, null, old);
        InterviewMessage answer = addMessage(sessionId, "user", "候选人回答", 1, AssessmentStatus.PENDING, old);
        addMessage(sessionId, "user", "刚刚回答", 2, AssessmentStatus.PENDING, LocalDateTime.now());
        addMessage(sessionId, "user", "已评分", 3, AssessmentStatus.SCORED, old);
        addMessage(sessionId, "user", "未评分", 4, AssessmentStatus.UNSCORED, old);
        addMessage(sessionId, "assistant", "后续问题", 5, null, old);
        when(llm.complete(any())).thenReturn(new ModelExecutionPort.CompletionResult("{\"score\":8,\"hint\":\"补充量化结果\"}", null));

        List<InterviewMessage> pending = messages.findPendingForJudge(LocalDateTime.now().minusMinutes(2), 100);
        assertThat(pending)
            .filteredOn(message -> message.getSessionId().equals(sessionId))
            .extracting(InterviewMessage::getId)
            .containsExactly(answer.getId());

        InterviewSession session = sessions.selectById(sessionId);
        JudgeOutcome outcome = judge.judgeAndPersist(session, answer);

        assertThat(outcome.status()).isEqualTo(JudgeOutcome.Status.COMPLETED);
        assertThat(status(answer.getId())).isEqualTo("SCORED");
        ArgumentCaptor<ModelExecutionPort.ModelExecutionRequest> request = ArgumentCaptor.forClass(ModelExecutionPort.ModelExecutionRequest.class);
        verify(llm).complete(request.capture());
        assertThat(request.getValue().snapshotId()).isEqualTo(session.getModelExecutionSnapshotId());
        assertThat(request.getValue().purpose()).isEqualTo("judge");

        JudgeOutcome repeated = judge.judgeAndPersist(session, messages.findById(answer.getId()));
        assertThat(repeated.status()).isEqualTo(JudgeOutcome.Status.COMPLETED);
        assertThat(repeated.result().score()).isEqualTo(8);
        verify(llm, times(1)).complete(any());
    }

    @Test
    void anUnscoredAnswerIsNotSubmittedAgain() {
        long sessionId = prepareSession("judge-unscored");
        LocalDateTime old = LocalDateTime.now().minusMinutes(10);
        addMessage(sessionId, "assistant", "请介绍项目", 0, null, old);
        InterviewMessage answer = addMessage(sessionId, "user", "候选人回答", 1, AssessmentStatus.PENDING, old);
        when(llm.complete(any())).thenThrow(new IllegalStateException("provider unavailable"));
        InterviewSession session = sessions.selectById(sessionId);

        JudgeOutcome first = judge.judgeAndPersist(session, answer);
        JudgeOutcome repeated = judge.judgeAndPersist(session, messages.findById(answer.getId()));

        assertThat(first.status()).isEqualTo(JudgeOutcome.Status.UNSCORED);
        assertThat(repeated.status()).isEqualTo(JudgeOutcome.Status.UNSCORED);
        assertThat(repeated.error()).isEqualTo("provider unavailable");
        assertThat(status(answer.getId())).isEqualTo("UNSCORED");
        verify(llm, times(1)).complete(any());
    }

    @Test
    void busyKeepsTheAnswerPendingWithoutCallingTheModel() {
        long sessionId = prepareSession("judge-busy");
        LocalDateTime old = LocalDateTime.now().minusMinutes(10);
        addMessage(sessionId, "assistant", "请介绍项目", 0, null, old);
        InterviewMessage answer = addMessage(sessionId, "user", "候选人回答", 1, AssessmentStatus.PENDING, old);
        String lockKey = "lock:judge:" + answer.getId();
        redis.opsForValue().set(lockKey, "another-worker", Duration.ofMinutes(1));
        try {
            JudgeOutcome outcome = judge.judgeAndPersist(sessions.selectById(sessionId), answer);

            assertThat(outcome.status()).isEqualTo(JudgeOutcome.Status.BUSY);
            assertThat(status(answer.getId())).isEqualTo("PENDING");
            verifyNoInteractions(llm);
        } finally {
            redis.delete(lockKey);
        }
    }

    private long prepareSession(String username) {
        long sessionId = InterviewDataFixtures.sessionInProgress(jdbc, username);
        jdbc.update("""
            INSERT INTO interview_contract (
              account_id, session_id, resume_id, position_id, target_position, jd_text,
              model_execution_snapshot_id, model, reasoning_level, workflow_version,
              capability_versions_json, rubric_json, context_snapshot_id, context_snapshot_json, frozen_at
            )
            SELECT account_id, id, resume_id, position_id, target_position, jd_text,
              model_execution_snapshot_id, 'test-model', 'AUTO', 'interview-chat',
              JSON_OBJECT('chatPrompt', 'interview.chat', 'judgePrompt', 'interview.judge',
                'reportPrompt', 'interview.report', 'summaryPrompt', 'interview.summary'),
              JSON_OBJECT('scoreMin', 1, 'scoreMax', 10, 'hintMaxLength', 255),
              UUID(),
              JSON_OBJECT('documents', JSON_ARRAY(), 'prompts', JSON_OBJECT(
                'chat', 'chat prompt', 'judge', 'judge prompt', 'report', 'report prompt', 'summary', 'summary prompt')),
              created_at
            FROM interview_session WHERE id = ?
            """, sessionId);
        return sessionId;
    }

    private InterviewMessage addMessage(long sessionId, String role, String content, int seq,
                                        AssessmentStatus status, LocalDateTime createdAt) {
        InterviewMessage message = new InterviewMessage();
        message.setSessionId(sessionId);
        message.setRole(role);
        message.setContent(content);
        message.setSeqNum(seq);
        message.setAssessmentStatus(status);
        if (status == AssessmentStatus.SCORED) {
            message.setScore(7);
        }
        message.setCreatedAt(createdAt);
        messages.add(message);
        if ("user".equals(role)) {
            jdbc.update("""
                INSERT INTO interview_turn (account_id, session_id, user_message_id, status, started_at)
                SELECT account_id, ?, ?, 'STARTED', ? FROM interview_session WHERE id = ?
                """, sessionId, message.getId(), createdAt, sessionId);
            jdbc.update("""
                INSERT INTO interview_assessment (account_id, turn_id, user_message_id, status, score, assessed_at)
                SELECT account_id, id, ?, ?, ?, ? FROM interview_turn WHERE user_message_id = ?
                """, message.getId(), status == null ? "PENDING" : status.name(), message.getScore(),
                status == AssessmentStatus.PENDING || status == null ? null : createdAt, message.getId());
        }
        return message;
    }

    private String status(long messageId) {
        return jdbc.queryForObject("SELECT assessment_status FROM interview_message WHERE id = ?", String.class, messageId);
    }
}
