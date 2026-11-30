package com.prelude.llm.application.port;

import com.prelude.llm.api.ModelExecutionPort.FrozenModelConfiguration;

public interface ModelExecutionSnapshotStore {

    Long insert(SnapshotRow snapshot);

    SnapshotRow findById(Long snapshotId);

    record SnapshotRow(
        Long id,
        Long accountId,
        Long profileId,
        String provider,
        String model,
        String reasoningLevel,
        String effectiveParametersJson,
        String capabilityVersion,
        String modelCapabilityJson,
        String fallbackCapabilitiesJson,
        Long credentialId,
        String customEndpointUrl
    ) {

        public SnapshotRow withModel(String model, String modelCapabilityJson) {
            return new SnapshotRow(
                id, accountId, profileId, provider, model, reasoningLevel,
                effectiveParametersJson, capabilityVersion, modelCapabilityJson,
                fallbackCapabilitiesJson, credentialId, customEndpointUrl);
        }

        public SnapshotRow withModelCapabilityJson(String modelCapabilityJson) {
            return new SnapshotRow(
                id, accountId, profileId, provider, model, reasoningLevel,
                effectiveParametersJson, capabilityVersion, modelCapabilityJson,
                fallbackCapabilitiesJson, credentialId, customEndpointUrl);
        }

        public SnapshotRow withFallbackCapabilitiesJson(String fallbackCapabilitiesJson) {
            return new SnapshotRow(
                id, accountId, profileId, provider, model, reasoningLevel,
                effectiveParametersJson, capabilityVersion, modelCapabilityJson,
                fallbackCapabilitiesJson, credentialId, customEndpointUrl);
        }

        public SnapshotRow withEffectiveParametersJson(String effectiveParametersJson) {
            return new SnapshotRow(
                id, accountId, profileId, provider, model, reasoningLevel,
                effectiveParametersJson, capabilityVersion, modelCapabilityJson,
                fallbackCapabilitiesJson, credentialId, customEndpointUrl);
        }
    }
}
