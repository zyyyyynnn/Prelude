import { useCallback, useEffect, useEffectEvent, useRef, useState } from 'react'
import { type VoiceStatus } from '@/shared/ui'
import type { InterviewMessageRecord } from './types'

type VoicePhase =
  | 'idle'
  | 'listening'
  | 'starting'
  | 'canceling-start'
  | 'recording'
  | 'transcribing'
  | 'awaiting-confirmation'
  | 'processing'
  | 'speaking'

interface VoicePayload {
  type: string
  status?: string
  text?: string
  chunk?: string
  data?: string
  message?: string
  terminal?: boolean
  id?: number
  score?: number
  hint?: string
}

function voiceStatus(phase: VoicePhase): VoiceStatus {
  if (phase === 'idle') return 'idle'
  if (phase === 'transcribing' || phase === 'processing') return 'processing'
  if (phase === 'speaking') return 'speaking'
  return 'listening'
}

function phaseForStatus(status?: string): VoicePhase | null {
  switch (status) {
    case 'stt_processing':
      return 'transcribing'
    case 'transcript_ready':
      return 'awaiting-confirmation'
    case 'tts_processing':
      return 'processing'
    default:
      return null
  }
}

interface ManagedAudio {
  release: () => void
}

function playVoiceAudio(base64Data: string, audios: Set<ManagedAudio>, onEnded: () => void) {
  const audio = new Audio(`data:audio/wav;base64,${base64Data}`)
  let settled = false
  const managed: ManagedAudio = {
    release: () => {
      if (settled) return
      settled = true
      audios.delete(managed)
      audio.onended = null
      audio.onerror = null
      audio.pause()
      audio.removeAttribute('src')
    },
  }
  const finish = () => {
    if (settled) return
    settled = true
    audios.delete(managed)
    onEnded()
  }
  audios.add(managed)
  audio.onended = finish
  audio.onerror = finish
  void audio.play().catch(finish)
}

function dispatchVoicePayload(
  payload: VoicePayload,
  ctx: {
    setPhase: (phase: VoicePhase) => void
    completeSpeech: () => void
    updatePhase: (update: (current: VoicePhase) => VoicePhase) => void
    playAudio: (base64Data: string) => void
    reportMessage: (message: InterviewMessageRecord, append?: boolean) => void
    reportTranscript: (text: string) => void
    onAccepted: (text: string) => void
    refreshSession: () => void
    reportError: (message: string) => void
    terminalError: (message: string) => void
    assistantId: React.MutableRefObject<number | null>
  },
) {
  if (payload.type === 'status') {
    if (payload.status === 'speech_end') {
      ctx.completeSpeech()
      return
    }
    const phase = phaseForStatus(payload.status)
    if (phase) ctx.setPhase(phase)
  } else if (payload.type === 'user_text' && payload.text) {
    ctx.setPhase('awaiting-confirmation')
    ctx.reportTranscript(payload.text)
  } else if (payload.type === 'user_accepted' && payload.id != null && payload.text) {
    ctx.reportMessage({ id: payload.id, role: 'user', content: payload.text }, true)
    ctx.onAccepted(payload.text)
  } else if (payload.type === 'text' && payload.chunk) {
    if (!ctx.assistantId.current) ctx.assistantId.current = Date.now() + 1
    ctx.reportMessage(
      {
        id: ctx.assistantId.current,
        role: 'assistant',
        content: payload.chunk,
        createdAt: new Date().toISOString(),
      },
      true,
    )
  } else if (payload.type === 'audio' && payload.data) {
    ctx.setPhase('speaking')
    ctx.playAudio(payload.data)
  } else if (payload.type === 'judge') {
    ctx.assistantId.current = null
    ctx.refreshSession()
  } else if (payload.type === 'error') {
    if (payload.terminal === false) {
      ctx.updatePhase((current) => (current === 'speaking' ? current : 'processing'))
      ctx.reportError(payload.message || '语音服务异常')
    } else {
      ctx.terminalError(payload.message || '语音服务异常')
    }
  }
}

function createMediaRecorder(
  media: MediaStream,
  onData: (data: ArrayBuffer) => void,
  onStopped: () => void,
): MediaRecorder {
  const next = new MediaRecorder(media, { mimeType: 'audio/webm' })
  let pendingAudio = Promise.resolve()
  next.ondataavailable = (event) => {
    if (!event.data.size) return
    pendingAudio = pendingAudio.then(async () => {
      const data = await event.data.arrayBuffer()
      onData(data)
    })
  }
  next.onstop = () => {
    media.getTracks().forEach((track) => track.stop())
    void pendingAudio.then(onStopped, onStopped)
  }
  return next
}

export function useVoiceInterview({
  enabled,
  sessionId,
  onMessage,
  onTranscript,
  onAccepted,
  onRefresh,
  onError,
  onTerminalError,
}: {
  enabled: boolean
  sessionId: number
  onMessage: (message: InterviewMessageRecord, append?: boolean) => void
  onTranscript: (text: string) => void
  onAccepted: (text: string) => void
  onRefresh: () => void
  onError: (message: string) => void
  onTerminalError: () => void
}) {
  const [phase, setPhase] = useState<VoicePhase>('idle')
  const [media, setMedia] = useState<MediaStream | null>(null)
  const phaseRef = useRef<VoicePhase>('idle')
  const socket = useRef<WebSocket | null>(null)
  const recorder = useRef<MediaRecorder | null>(null)
  const stream = useRef<MediaStream | null>(null)
  const audios = useRef(new Set<ManagedAudio>())
  const audioQueue = useRef<string[]>([])
  const playingAudio = useRef(false)
  const speechComplete = useRef(false)
  const startReturnPhase = useRef<VoicePhase>('listening')
  const assistantId = useRef<number | null>(null)
  const closing = useRef(false)
  const terminal = useRef(false)
  const reportMessage = useEffectEvent(onMessage)
  const reportTranscript = useEffectEvent(onTranscript)
  const reportAccepted = useEffectEvent(onAccepted)
  const refreshSession = useEffectEvent(onRefresh)
  const reportError = useEffectEvent(onError)
  const exitVoice = useEffectEvent(onTerminalError)

  const transition = useCallback((next: VoicePhase | ((current: VoicePhase) => VoicePhase)) => {
    const resolved = typeof next === 'function' ? next(phaseRef.current) : next
    phaseRef.current = resolved
    setPhase(resolved)
  }, [])

  const playNextAudio = useCallback(
    function playNext() {
      if (playingAudio.current) return
      const next = audioQueue.current.shift()
      if (!next) return
      playingAudio.current = true
      transition('speaking')
      playVoiceAudio(next, audios.current, () => {
        playingAudio.current = false
        playNext()
        if (!playingAudio.current) {
          transition(speechComplete.current ? 'listening' : 'processing')
        }
      })
    },
    [transition],
  )

  const close = useCallback(() => {
    closing.current = true
    if (recorder.current?.state === 'recording') recorder.current.stop()
    stream.current?.getTracks().forEach((track) => track.stop())
    socket.current?.close()
    for (const audio of audios.current) {
      audio.release()
    }
    audios.current.clear()
    audioQueue.current = []
    playingAudio.current = false
    speechComplete.current = false
    assistantId.current = null
    recorder.current = null
    stream.current = null
    socket.current = null
    setMedia(null)
    transition('idle')
  }, [transition])

  useEffect(() => {
    if (!enabled) return
    closing.current = false
    terminal.current = false
    const terminalError = (message: string) => {
      if (terminal.current) return
      terminal.current = true
      close()
      exitVoice()
      reportError(message)
    }
    const protocol = location.protocol === 'https:' ? 'wss' : 'ws'
    const ws = new WebSocket(`${protocol}://${location.host}/api/ws`)
    let active = true
    const isCurrentConnection = () => active && socket.current === ws
    ws.binaryType = 'arraybuffer'
    ws.onopen = () => {
      if (!isCurrentConnection()) return
      ws.send(JSON.stringify({ type: 'start', sessionId }))
      transition('listening')
    }
    ws.onmessage = (event) => {
      if (!isCurrentConnection()) return
      try {
        const payload = JSON.parse(String(event.data)) as VoicePayload
        dispatchVoicePayload(payload, {
          setPhase: transition,
          completeSpeech: () => {
            speechComplete.current = true
            assistantId.current = null
            transition(
              playingAudio.current || audioQueue.current.length > 0 ? 'speaking' : 'listening',
            )
          },
          updatePhase: transition,
          playAudio: (base64Data) => {
            audioQueue.current.push(base64Data)
            playNextAudio()
          },
          reportMessage,
          reportTranscript,
          onAccepted: reportAccepted,
          refreshSession,
          reportError,
          terminalError,
          assistantId,
        })
      } catch {
        terminalError('语音服务返回了无法识别的数据')
      }
    }
    ws.onerror = () => {
      if (isCurrentConnection()) terminalError('语音连接异常，已切回文字模式')
    }
    ws.onclose = () => {
      if (!isCurrentConnection()) return
      if (!closing.current) terminalError('语音连接已断开，已切回文字模式')
      else transition('idle')
    }
    socket.current = ws
    return () => {
      active = false
      close()
    }
  }, [close, enabled, playNextAudio, sessionId, transition])

  async function startRecording() {
    const current = phaseRef.current
    if (current !== 'listening' && current !== 'awaiting-confirmation') return
    if (!navigator.mediaDevices?.getUserMedia) {
      onError('当前浏览器不支持语音录制')
      return
    }
    const activeSocket = socket.current
    if (!activeSocket || activeSocket.readyState !== WebSocket.OPEN) {
      onError('语音连接尚未就绪')
      return
    }
    startReturnPhase.current = current
    transition('starting')
    let acquiredMedia: MediaStream | null = null
    try {
      acquiredMedia = await navigator.mediaDevices.getUserMedia({ audio: true })
      if (closing.current || socket.current !== activeSocket || phaseRef.current !== 'starting') {
        acquiredMedia.getTracks().forEach((track) => track.stop())
        if (phaseRef.current === 'canceling-start') transition(startReturnPhase.current)
        return
      }
      setMedia(acquiredMedia)
      const next = createMediaRecorder(
        acquiredMedia,
        (buffer) => {
          if (
            recorder.current === next &&
            socket.current === activeSocket &&
            (phaseRef.current === 'recording' || phaseRef.current === 'transcribing')
          ) {
            socket.current.send(buffer)
          }
        },
        () => {
          if (
            socket.current === activeSocket &&
            (phaseRef.current === 'recording' || phaseRef.current === 'transcribing')
          ) {
            transition('transcribing')
            activeSocket.send(JSON.stringify({ type: 'stop' }))
          }
        },
      )
      stream.current = acquiredMedia
      recorder.current = next
      next.start(250)
      speechComplete.current = false
      if (startReturnPhase.current === 'awaiting-confirmation') {
        activeSocket.send(JSON.stringify({ type: 'start', sessionId }))
      }
      transition('recording')
    } catch {
      if (recorder.current?.state === 'recording') recorder.current.stop()
      acquiredMedia?.getTracks().forEach((track) => track.stop())
      if (phaseRef.current === 'starting' || phaseRef.current === 'canceling-start') {
        transition(startReturnPhase.current)
      }
      if (!closing.current && socket.current === activeSocket)
        onError('无法访问麦克风，请检查浏览器权限')
    }
  }

  function stopRecording() {
    if (phaseRef.current === 'starting') {
      transition('canceling-start')
      return
    }
    if (phaseRef.current !== 'recording') return
    transition('transcribing')
    recorder.current?.stop()
  }

  function submit(content: string) {
    const activeSocket = socket.current
    if (
      !activeSocket ||
      activeSocket.readyState !== WebSocket.OPEN ||
      phaseRef.current !== 'awaiting-confirmation'
    )
      return false
    activeSocket.send(JSON.stringify({ type: 'submit', text: content }))
    speechComplete.current = false
    transition('processing')
    return true
  }

  async function toggleRecording() {
    if (phaseRef.current === 'recording') stopRecording()
    else await startRecording()
  }

  return {
    status: voiceStatus(phase),
    busy:
      phase === 'starting' ||
      phase === 'canceling-start' ||
      phase === 'transcribing' ||
      phase === 'processing' ||
      phase === 'speaking',
    recording: phase === 'recording',
    awaitingConfirmation: phase === 'awaiting-confirmation',
    media,
    startRecording,
    stopRecording,
    toggleRecording,
    submit,
    close,
  }
}
