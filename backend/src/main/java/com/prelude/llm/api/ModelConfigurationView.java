package com.prelude.llm.api;

import java.util.List;

public record ModelConfigurationView(
    String provider,
    String model,
    String customEndpointUrl,
    boolean hasApiKey,
    String apiKeyMasked,
    String reasoningLevel,
    Integer maxOutputTokens,
    List<String> fallbackModels,
    ModelCapabilityResponse capability
) {
}
