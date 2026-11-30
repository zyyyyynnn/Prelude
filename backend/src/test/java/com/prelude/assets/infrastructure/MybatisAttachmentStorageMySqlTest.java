package com.prelude.assets.infrastructure;

import com.prelude.assets.application.port.AttachmentStorage;
import com.prelude.test.AccountFixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "PRELUDE_MYSQL_SMOKE", matches = "true")
@SpringBootTest(properties = "spring.rabbitmq.listener.simple.auto-startup=false")
class MybatisAttachmentStorageMySqlTest {

    @Autowired
    private AttachmentStorage storage;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void unboundBatchLookupReturnsIdsInAscendingOrder() {
        long accountId = AccountFixtures.create(jdbc, "attachment-order");
        try {
            long first = insertAttachment(accountId);
            long second = insertAttachment(accountId);
            long third = insertAttachment(accountId);

            List<Long> ids = storage.findUnboundOwned(accountId, List.of(third, first, second)).stream()
                .map(AttachmentStorage.AttachmentRow::id)
                .toList();

            assertThat(ids).containsExactly(first, second, third);
        } finally {
            jdbc.update("DELETE FROM attachment WHERE account_id = ?", accountId);
            jdbc.update("DELETE FROM asset WHERE account_id = ?", accountId);
            jdbc.update("DELETE FROM user_account WHERE id = ?", accountId);
        }
    }

    private long insertAttachment(long accountId) {
        jdbc.update("INSERT INTO asset (account_id, kind, object_key, media_type, byte_size, status)"
                + " VALUES (?, 'attachment', ?, 'text/plain', 1, 'READY')",
            accountId, UUID.randomUUID().toString());
        long assetId = jdbc.queryForObject("SELECT MAX(id) FROM asset WHERE account_id = ?", Long.class, accountId);
        jdbc.update("INSERT INTO attachment (account_id, asset_id, file_name, extracted_text)"
            + " VALUES (?, ?, 'notes.txt', 'notes')", accountId, assetId);
        return jdbc.queryForObject("SELECT MAX(id) FROM attachment WHERE account_id = ?", Long.class, accountId);
    }
}
