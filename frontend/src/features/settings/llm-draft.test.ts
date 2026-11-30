import { describe, expect, it } from 'vite-plus/test'
import { createProviderDraft } from './llm-draft'
import type { LlmConfigPayload } from './types'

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
