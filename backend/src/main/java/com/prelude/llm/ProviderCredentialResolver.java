package com.prelude.llm;

import com.prelude.llm.application.port.ProviderCredentialStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class ProviderCredentialResolver {

    private final ProviderCredentialStore credentialStore;
    private final ProviderSecretCipher secretCipher;

    String resolve(Long accountId, Long credentialId) {
        String encryptedKey = credentialStore.findOwnedEncryptedKey(accountId, credentialId);
        return encryptedKey == null ? null : secretCipher.decrypt(encryptedKey);
    }
}
