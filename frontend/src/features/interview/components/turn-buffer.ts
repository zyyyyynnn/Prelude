import type { InterviewMessageRecord, InterviewSessionStatus } from '../types'

export const MAX_CONTEXT_MESSAGES = 20

export function buildOptimisticTurn(
  visible: InterviewMessageRecord[],
  content: string,
  autoStart: boolean,
  now: number = Date.now(),
  retryOfMessageId?: number,
): { messages: InterviewMessageRecord[]; assistantId: number; context: InterviewMessageRecord[] } {
  const optimisticId = now
  const assistantId = now + 1
  const base = [...visible]
  if (!autoStart && retryOfMessageId == null) {
    base.push({ id: optimisticId, role: 'user', content, createdAt: new Date(now).toISOString() })
  }
  base.push({
    id: assistantId,
    role: 'assistant',
    content: '',
    createdAt: new Date(now).toISOString(),
  })
  const context = base.filter((item) => item.id !== assistantId).slice(-MAX_CONTEXT_MESSAGES)
  return { messages: base, assistantId, context }
}

export function retryOrSupersedeTarget(
  last: InterviewMessageRecord | undefined,
  content: string,
): { retryOfMessageId?: number; supersedesMessageId?: number } {
  if (last?.role !== 'user') return {}
  return content.trim() === last.content.trim()
    ? { retryOfMessageId: last.id }
    : { supersedesMessageId: last.id }
}

export function failedUserMessage(
  messages: InterviewMessageRecord[] | undefined,
  content: string,
  retryOfMessageId?: number,
): InterviewMessageRecord | undefined {
  if (retryOfMessageId != null) return messages?.find((item) => item.id === retryOfMessageId)
  return [...(messages ?? [])]
    .reverse()
    .find((item) => item.role === 'user' && item.content.trim() === content.trim())
}

export function shouldAutoStart(
  session: { messages: InterviewMessageRecord[]; status?: InterviewSessionStatus } | undefined,
  sessionId: number,
  autoStartedSessionId: number | null,
): boolean {
  if (!session || session.messages.length || autoStartedSessionId === sessionId) return false
  return session.status !== 'finished'
}
