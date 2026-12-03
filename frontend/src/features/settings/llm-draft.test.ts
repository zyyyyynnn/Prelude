import { describe, expect, it } from 'vite-plus/test'
import {
  buildLlmPayload,
  CLEAR_API_KEY,
  createProviderDraft,
  savedKeyMatchesScope,
} from './llm-draft'
import type { LlmConfigPayload, LlmConfigResponse } from './types'

describe('buildLlmPayload', () => {
  const draft: LlmConfigPayload = {
    provider: 'deepseek',
    model: 'deepseek-v4-pro',
    apiKey: undefined,
    reasoningLevel: 'AUTO',
    maxOutputTokens: 4096,
    fallbackModels: [],
  }

  it('sends the clear sentinel only for an explicit clear intent', () => {
    expect(buildLlmPayload(draft, false, 'clear').apiKey).toBe(CLEAR_API_KEY)
    expect(buildLlmPayload(draft, false, 'keep').apiKey).toBeUndefined()
  })
})

describe('savedKeyMatchesScope', () => {
  const config: LlmConfigResponse = {
    provider: 'deepseek',
    model: 'deepseek-v4-pro',
    customEndpointUrl: null,
    hasApiKey: true,
    apiKeyMasked: 'sk-***',
    reasoningLevel: 'AUTO',
    maxOutputTokens: 4096,
    fallbackModels: [],
    capability: {
      provider: 'deepseek',
      model: 'deepseek-v4-pro',
      reasoning: true,
      structuredOutput: true,
      toolCalling: true,
      streaming: true,
      vision: false,
      multilingual: false,
      longContext: false,
      embedding: false,
      nativeRealtimeVoice: false,
      supportedReasoningLevels: ['AUTO'],
    },
  }

  it('accepts only the saved provider and endpoint scope', () => {
    expect(
      savedKeyMatchesScope(config, {
        provider: 'deepseek',
        model: 'deepseek-v4-pro',
        reasoningLevel: 'AUTO',
      }),
    ).toBe(true)
    expect(
      savedKeyMatchesScope(config, {
        provider: 'openai-chat-completions',
        customEndpointUrl: 'https://example.com/v1',
        model: 'account-model',
      }),
    ).toBe(false)
  })
})

describe('createProviderDraft', () => {
  it('clears model, credential, reasoning, and fallback state when switching provider', () => {
    const current: LlmConfigPayload = {
      provider: 'deepseek',
      model: 'deepseek-v4-pro',
      customEndpointUrl: 'https://old.example.test',
      apiKey: 'old-secret',
      reasoningLevel: 'HIGH',
      maxOutputTokens: 4096,
      fallbackModels: ['old-fallback'],
    }

    expect(createProviderDraft(current, 'openai-chat-completions')).toEqual({
      provider: 'openai-chat-completions',
      model: '',
      customEndpointUrl: '',
      apiKey: undefined,
      reasoningLevel: 'AUTO',
      maxOutputTokens: 4096,
      fallbackModels: [],
    })
  })
})
