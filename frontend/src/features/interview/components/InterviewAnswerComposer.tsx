import { useRef, useState, type FormEvent } from 'react'
import type { AttachmentItem } from '@/features/assets'
import type { InterviewMessageRecord } from '../types'
import { useVoiceInterview } from '../useVoiceInterview'
import { AnswerComposerSurface } from './AnswerComposerSurface'

export function InterviewAnswerComposer({
  sessionId,
  resumeName,
  positionName,
  modelName,
  attachments,
  jdMatched,
  disabled,
  sending,
  onSend,
  onMessage,
  onRefresh,
  onError,
}: {
  sessionId: number
  resumeName?: string
  positionName: string
  modelName: string
  attachments: AttachmentItem[]
  jdMatched: boolean
  disabled: boolean
  sending: boolean
  onSend: (value: string) => void
  onMessage: (message: InterviewMessageRecord, append?: boolean) => void
  onRefresh: () => void
  onError: (message: string) => void
}) {
  const [answer, setAnswer] = useState('')
  const answerRef = useRef('')
  const [voiceOpen, setVoiceOpen] = useState(false)
  const pendingVoiceAnswer = useRef<string | null>(null)
  const lastTranscript = useRef<string | null>(null)

  function updateAnswer(next: string | ((current: string) => string)) {
    const value = typeof next === 'function' ? next(answerRef.current) : next
    answerRef.current = value
    setAnswer(value)
  }
  const voiceState = useVoiceInterview({
    enabled: voiceOpen,
    sessionId,
    onMessage,
    // What the microphone heard lands in the draft, never in the thread: the candidate
    // reads it back and sends it themselves.
    onTranscript: (text) => {
      const current = answerRef.current
      if (!current.trim()) {
        lastTranscript.current = text
        updateAnswer(text)
      } else if (lastTranscript.current !== null && current === lastTranscript.current) {
        lastTranscript.current = text
        updateAnswer(text)
      } else {
        lastTranscript.current = null
        updateAnswer(`${current}\n${text}`)
      }
    },
    onAccepted: (text) => {
      if (pendingVoiceAnswer.current !== text) return
      pendingVoiceAnswer.current = null
      lastTranscript.current = null
      if (answerRef.current.trim() === text) updateAnswer('')
    },
    onRefresh,
    onError,
    onTerminalError: () => setVoiceOpen(false),
  })

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const value = answer.trim()
    if (!value || sending || disabled || (voiceOpen && (voiceState.busy || voiceState.recording)))
      return
    if (voiceOpen && voiceState.awaitingConfirmation) {
      if (!voiceState.submit(value)) return
      pendingVoiceAnswer.current = value
    } else {
      onSend(value)
      lastTranscript.current = null
      updateAnswer('')
    }
  }

  return (
    <AnswerComposerSurface
      answer={answer}
      attachments={attachments}
      disabled={disabled}
      jdMatched={jdMatched}
      modelName={modelName}
      positionName={positionName}
      resumeName={resumeName}
      sending={sending}
      voiceControlsDisabled={voiceOpen && voiceState.busy}
      voice={
        voiceOpen
          ? {
              status: voiceState.status,
              recording: voiceState.recording,
              media: voiceState.media,
            }
          : undefined
      }
      onAnswerChange={updateAnswer}
      onHoldEnd={voiceState.stopRecording}
      onHoldStart={() => void voiceState.startRecording()}
      onSubmit={submit}
      onToggleVoice={() => {
        if (!voiceOpen) {
          setVoiceOpen(true)
          return
        }
        voiceState.close()
        setVoiceOpen(false)
      }}
    />
  )
}
