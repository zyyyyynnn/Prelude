import type { InterviewMessageRecord, InterviewSessionDetailResponse } from '../types'
import { interviewQueryKeys } from '../query-keys'

export type SessionReportCache = {
  setQueryData(
    key: ReturnType<typeof interviewQueryKeys.session>,
    updater: (
      old: InterviewSessionDetailResponse | undefined,
    ) => InterviewSessionDetailResponse | undefined,
  ): void
}

export function handleInterviewStreamEvent(
  event: { name: string; data: string },
  assistantId: number,
  sessionId: number,
  cache: SessionReportCache,
  callbacks: {
    updateMessage: (msg: InterviewMessageRecord, append?: boolean) => void
    setMessages: (
      updater: (prev: InterviewMessageRecord[] | null) => InterviewMessageRecord[] | null,
    ) => void
    setShowReport: (show: boolean) => void
    onError: (msg: string) => void
  },
) {
  const { name, data } = event
  if (name === 'message') {
    callbacks.updateMessage({ id: assistantId, role: 'assistant', content: data }, true)
    return
  }
  if (name === 'report_ready') {
    cache.setQueryData(interviewQueryKeys.session(sessionId), (old) =>
      old ? { ...old, summaryReport: data, status: 'finished' } : old,
    )
    callbacks.setShowReport(true)
    return
  }
  if (name === 'judge') {
    try {
      const result = JSON.parse(data) as {
        score?: number
        hint?: string
        assessmentStatus?: InterviewMessageRecord['assessmentStatus']
        assessmentError?: string
      }
      callbacks.setMessages((list) => {
        const next = [...(list ?? [])]
        const index = next.findLastIndex((item) => item.role === 'user')
        if (index >= 0) {
          next[index] = {
            ...next[index],
            score: result.score,
            hint: result.hint,
            assessmentStatus: result.assessmentStatus,
            assessmentError: result.assessmentError,
          }
        }
        return next
      })
    } catch {
      callbacks.onError('评分数据无法解析')
    }
    return
  }
  if (name === 'error') {
    throw new Error(data)
  }
}
