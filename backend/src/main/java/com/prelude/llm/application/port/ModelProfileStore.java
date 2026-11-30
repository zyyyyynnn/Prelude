package com.prelude.llm.application.port;

import java.util.Optional;

public interface ModelProfileStore {

    Optional<ProfileRow> findActiveByAccount(Long accountId);

    Optional<ProfileRow> findActiveForUpdate(Long accountId);

    ProfileRow insert(ProfileRow profile);

    void update(ProfileRow profile);

    record ProfileRow(
        Long id,
        Long accountId,
        String provider,
        String model,
        String customEndpointUrl,
        String reasoningLevel,
        String effectiveParametersJson,
        String modelCapabilityJson,
        String fallbackCapabilitiesJson,
        Long credentialId
    ) {
    }
}
