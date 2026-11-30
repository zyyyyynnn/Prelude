package com.prelude.interview.application;

import com.prelude.interview.application.repository.InterviewMessageRepository;
import com.prelude.test.InterviewDataFixtures;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Message numbering against real MySQL: the session row lock and current read serialize
 * allocation, while the unique key remains a collision backstop.
 */
@EnabledIfEnvironmentVariable(named = "PRELUDE_MYSQL_SMOKE", matches = "true")
@SpringBootTest(properties = "spring.rabbitmq.listener.simple.auto-startup=false")
class InterviewMessageOrderMySqlTest {

    @Autowired
    private InterviewMessageService messages;

    @Autowired
    private InterviewMessageRepository messageRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ExecutorService executor = Executors.newFixedThreadPool(6);

    @AfterEach
    void shutdownExecutor() {
        executor.shutdownNow();
    }

    @Test
    void theSchemaRefusesASecondMessageWithTheSameNumberInOneSession() {
        long sessionId = sessionWithStage("message-order-key");
        append(sessionId, 0, "first");

        assertThatThrownBy(() -> append(sessionId, 0, "collision"))
            .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void concurrentAppendsLeaveOneSessionWithNoGapAndNoDuplicate() throws Exception {
        long sessionId = sessionWithStage("message-order-race");
        CyclicBarrier start = new CyclicBarrier(6);

        List<Future<Integer>> writes = new ArrayList<>();
        for (int writer = 0; writer < 6; writer++) {
            int index = writer;
            writes.add(executor.submit(() -> {
                start.await();
                return messages.insertUserMessage(sessionId, "answer-" + index).getSeqNum();
            }));
        }

        List<Integer> allocated = new ArrayList<>();
        for (Future<Integer> write : writes) {
            allocated.add(write.get());
        }

        assertThat(allocated).containsExactlyInAnyOrder(0, 1, 2, 3, 4, 5);
        assertThat(seqNums(sessionId)).containsExactly(0, 1, 2, 3, 4, 5);
    }

    @Test
    void anAppendInsideAnOpenTransactionNumbersPastWhatAnotherTransactionCommitted() {
        long sessionId = sessionWithStage("message-order-snapshot");
        TransactionTemplate opened = new TransactionTemplate(transactionManager);
        TransactionTemplate elsewhere = new TransactionTemplate(transactionManager);
        elsewhere.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        opened.executeWithoutResult(status -> {
            assertThat(messageRepository.findLatest(sessionId)).isNull();
            elsewhere.execute(withoutResult -> messages.insertUserMessage(sessionId, "committed elsewhere"));
            messages.insertUserMessage(sessionId, "appended after it");
        });

        assertThat(seqNums(sessionId)).containsExactly(0, 1);
    }

    private long sessionWithStage(String accountPrefix) {
        long sessionId = InterviewDataFixtures.sessionInProgress(jdbcTemplate, accountPrefix);
        jdbcTemplate.update(
            "INSERT INTO interview_stage (session_id, stage_name, boundary_seq, awaiting_answer) VALUES (?, 'warmup', -1, FALSE)",
            sessionId);
        return sessionId;
    }

    private List<Integer> seqNums(long sessionId) {
        return jdbcTemplate.queryForList(
            "SELECT seq_num FROM interview_message WHERE session_id = ? ORDER BY seq_num",
            Integer.class, sessionId);
    }

    private void append(long sessionId, int seqNum, String content) {
        InterviewDataFixtures.insert(jdbcTemplate,
            "INSERT INTO interview_message (session_id, role, content, seq_num) VALUES (?, 'user', ?, ?)",
            sessionId, content, seqNum);
    }
}
