package com.prelude.llm.application.port;

import java.util.Optional;

public interface ProviderCredentialStore {

    String SYSTEM_SCOPE = "system";

    String findOwnedEncryptedKey(Long accountId, Long credentialId);

    Optional<CredentialRow> findById(Long credentialId);

    CredentialRow insert(CredentialRow credential);

    record CredentialRow(
        Long id,
        Long accountId,
        String provider,
        String scopeKey,
        String apiKeyEncrypted
    ) {
    }
}
