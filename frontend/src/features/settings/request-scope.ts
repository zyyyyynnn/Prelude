export type LlmRequestScope = {
  accountId: number
  provider: string
  baseUrl: string
  model: string
  generation: number
  apiKey?: string
}

export function isSameLlmRequestScope(current: LlmRequestScope, requested: LlmRequestScope) {
  return (
    current.accountId === requested.accountId &&
    current.generation === requested.generation &&
    current.provider === requested.provider &&
    current.baseUrl === requested.baseUrl &&
    current.model === requested.model
  )
}
