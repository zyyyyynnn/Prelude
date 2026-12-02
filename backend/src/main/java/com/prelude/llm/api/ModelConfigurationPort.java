package com.prelude.llm.api;

public interface ModelConfigurationPort {

    ModelConfigurationView currentConfiguration(Long accountId);

    ModelConfigurationView saveConfiguration(Long accountId, SaveConfigurationCommand command);
}
