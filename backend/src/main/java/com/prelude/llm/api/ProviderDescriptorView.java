package com.prelude.llm.api;

import java.util.List;

public record ProviderDescriptorView(
    String providerKey,
    String displayName,
    boolean customEndpoint,
    List<ModelCapabilityResponse> models
) {
}
