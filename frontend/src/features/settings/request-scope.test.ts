import { describe, expect, it } from 'vite-plus/test'
import { isSameLlmRequestScope, type LlmRequestScope } from './request-scope'

const requested: LlmRequestScope = {
  accountId: 1,
  provider: 'deepseek',
  baseUrl: '',
  model: 'deepseek-v4-pro',
  generation: 2,
}

describe('isSameLlmRequestScope', () => {
  it('accepts the same account, generation, provider, endpoint, and model', () => {
    expect(isSameLlmRequestScope({ ...requested }, requested)).toBe(true)
  })

  it.each([
    ['account', { accountId: 2 }],
    ['generation', { generation: 3 }],
    ['provider', { provider: 'openai-chat-completions' }],
    ['endpoint', { baseUrl: 'https://example.com/v1' }],
    ['model', { model: 'deepseek-v4-flash' }],
  ])('rejects a late response after a %s change', (_label, patch) => {
    expect(isSameLlmRequestScope({ ...requested, ...patch }, requested)).toBe(false)
  })
})
