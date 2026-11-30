package com.prelude.llm;

import com.prelude.llm.api.VoiceModelAccessPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class VoiceModelAccessAdapter implements VoiceModelAccessPort {

    @Value("${prelude.llm.provider.openai.base-url:https://api.openai.com/v1}")
    private String openAiBaseUrl;

    @Value("${prelude.llm.provider.openai.api-key:}")
    private String openAiSystemKey;

    @Override
    public VoiceModelAccess resolveForAccount(Long accountId, Long snapshotId) {
        if (openAiSystemKey == null || openAiSystemKey.isBlank() || openAiSystemKey.startsWith("${")) {
            throw new IllegalStateException("缺少可用的 OpenAI 语音访问密钥");
        }
        return new VoiceModelAccess(EndpointRoots.trimTrailingSlash(openAiBaseUrl), openAiSystemKey);
    }
}
