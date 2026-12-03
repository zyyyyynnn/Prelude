import { useEffect, useRef, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { fetchSession, finishInterview, streamInterview } from '../api'
import { interviewQueryKeys } from '../query-keys'
import type { InterviewMessageRecord, InterviewSessionDetailResponse } from '../types'
import { applyMessageUpdate } from './message-updates'
import {
  buildOptimisticTurn,
  failedUserMessage,
  retryOrSupersedeTarget,
  shouldAutoStart,
} from './turn-buffer'
import { handleInterviewStreamEvent, type SessionReportCache } from './interview-turn-stream'

type FailedTurn = {
  sessionId: number
  content: string
  error: string
  retryOfMessageId?: number
}

export function useInterviewSession(sessionId: number, onError: (message: string) => void) {
  const client = useQueryClient()
  const [messages, setMessages] = useState<InterviewMessageRecord[] | null>(null)
  const [showReport, setShowReport] = useState(false)
  const [failedTurn, setFailedTurn] = useState<FailedTurn | null>(null)
  const abort = useRef<AbortController | null>(null)
  const autoStartedSessionId = useRef<number | null>(null)
  const session = useQuery({
    queryKey: interviewQueryKeys.session(sessionId),
    queryFn: ({ signal }) => fetchSession(sessionId, signal),
    refetchInterval: (query) => (query.state.data?.status === 'generating' ? 2000 : false),
  })
  const current = session.data
  const visibleMessages = messages ?? current?.messages ?? []
  const failedTurnForSession = failedTurn?.sessionId === sessionId ? failedTurn : null

  useEffect(
    () => () => {
      abort.current?.abort()
    },
    [],
  )

  function updateMessage(message: InterviewMessageRecord, append = false) {
    setMessages((existing) => applyMessageUpdate(existing, current?.messages, message, append))
  }

  const sessionCache: SessionReportCache = {
    setQueryData: (key, updater) => {
      client.setQueryData<InterviewSessionDetailResponse>(key, updater)
    },
  }

  const send = useMutation({
    mutationFn: async ({
      content,
      autoStart = false,
      retryOfMessageId,
      supersedesMessageId,
    }: {
      content: string
      autoStart?: boolean
      retryOfMessageId?: number
      supersedesMessageId?: number
    }) => {
      const {
        messages: base,
        assistantId,
        context,
      } = buildOptimisticTurn(visibleMessages, content, autoStart, Date.now(), retryOfMessageId)
      setMessages(base)
      abort.current?.abort()
      abort.current = new AbortController()
      await streamInterview(
        sessionId,
        {
          content,
          messages: context,
          ...(retryOfMessageId == null ? {} : { retryOfMessageId }),
          ...(supersedesMessageId == null ? {} : { supersedesMessageId }),
        },
        (event) =>
          handleInterviewStreamEvent(event, assistantId, sessionId, sessionCache, {
            updateMessage,
            setMessages,
            setShowReport,
            onError,
          }),
        abort.current.signal,
        autoStart,
      )
    },
    onMutate: () => {
      setFailedTurn(null)
    },
    onSuccess: async () => {
      setFailedTurn(null)
      await session.refetch()
      setMessages(null)
      await client.invalidateQueries({ queryKey: interviewQueryKeys.sessions() })
    },
    onError: async (error, variables) => {
      if (error.name === 'AbortError') return
      const message = error.message.trim() || '本轮回答失败，请重试'
      if (variables.autoStart) {
        onError(message)
        await session.refetch().catch(() => undefined)
      } else {
        const refreshed = await session.refetch().catch(() => undefined)
        const failed = failedUserMessage(
          refreshed?.data?.messages ?? current?.messages,
          variables.content,
          variables.retryOfMessageId,
        )
        setFailedTurn({
          sessionId,
          content: variables.content,
          error: message,
          retryOfMessageId: failed?.id,
        })
      }
      setMessages(null)
    },
  })

  const { mutate: appendTurn } = send

  useEffect(() => {
    if (!shouldAutoStart(current, sessionId, autoStartedSessionId.current)) return
    const timer = window.setTimeout(() => {
      if (autoStartedSessionId.current === sessionId) return
      autoStartedSessionId.current = sessionId
      appendTurn({ content: '', autoStart: true })
    }, 0)
    return () => window.clearTimeout(timer)
  }, [current, appendTurn, sessionId])

  const finish = useMutation({
    mutationFn: () => finishInterview(sessionId),
    onSuccess: async (result) => {
      setShowReport(true)
      client.setQueryData<InterviewSessionDetailResponse>(
        interviewQueryKeys.session(sessionId),
        (old) =>
          old
            ? {
                ...old,
                status: result.status ?? 'generating',
                summaryReport: result.summaryReport || old.summaryReport,
              }
            : old,
      )
      await client.invalidateQueries({ queryKey: interviewQueryKeys.sessions() })
    },
    onError: (error) => onError(error.message),
  })
  function retryFailedTurn() {
    if (!failedTurnForSession || send.isPending) return
    send.mutate({
      content: failedTurnForSession.content,
      retryOfMessageId: failedTurnForSession.retryOfMessageId,
    })
  }
  return {
    session,
    current,
    messages: visibleMessages,
    showReport,
    setShowReport,
    sending: send.isPending,
    finishing: finish.isPending,
    failedTurn: failedTurnForSession,
    send: (content: string) => {
      send.mutate({ content, ...retryOrSupersedeTarget(visibleMessages.at(-1), content) })
    },
    retryFailedTurn,
    dismissFailedTurn: () => setFailedTurn(null),
    finish: () => finish.mutate(),
    updateMessage,
    refresh: () => void session.refetch(),
  }
}
