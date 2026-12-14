import { ErrorState, LoadingState, useFeedback, GeneratingSurface } from '@/shared/ui'
import { useLayoutEffect, useRef, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { fetchResumes, resumeQueryKeys } from '@/features/resume'
import { printInterviewReport, ReportPanel } from '@/features/report'
import { REASONING_LABELS } from '@/features/settings'
import { InterviewAnswerComposer } from './InterviewAnswerComposer'
import { MessageThread } from './MessageThread'
import { TranscriptScroll } from './transcript-scroll'
import { TurnErrorNotice } from './TurnErrorNotice'
import { useInterviewSession } from './useInterviewSession'
import { WorkspaceHeader } from './WorkspaceHeader'

function frozenModelLabel(model?: string, reasoningLevel?: string) {
  const knownLevel =
    reasoningLevel && reasoningLevel in REASONING_LABELS
      ? REASONING_LABELS[reasoningLevel as keyof typeof REASONING_LABELS]
      : reasoningLevel
  return knownLevel ? `${model ?? '模型信息不可用'} · ${knownLevel}` : (model ?? '模型信息不可用')
}

export function InterviewSession({ sessionId }: { sessionId: number }) {
  const feedback = useFeedback()
  const [printing, setPrinting] = useState(false)
  const controller = useInterviewSession(sessionId, (message) => feedback.notify(message, 'error'))
  const workspace = useRef<HTMLDivElement>(null)
  const composer = useRef<HTMLDivElement>(null)
  const resumes = useQuery({
    queryKey: resumeQueryKeys.list(),
    queryFn: ({ signal }) => fetchResumes(signal),
  })
  useLayoutEffect(() => {
    const container = workspace.current
    const overlay = composer.current
    if (!container || !overlay) {
      container?.style.removeProperty('--layout-composer-reserve-block-size')
      return
    }
    const reserve = () => {
      container.style.setProperty(
        '--layout-composer-reserve-block-size',
        `${Math.ceil(overlay.getBoundingClientRect().height)}px`,
      )
    }
    reserve()
    const observer = new ResizeObserver(reserve)
    observer.observe(overlay)
    return () => {
      observer.disconnect()
      container.style.removeProperty('--layout-composer-reserve-block-size')
    }
  }, [
    controller.current?.status,
    controller.current?.summaryReport,
    controller.failedTurn,
    controller.showReport,
  ])
  if (controller.session.isPending)
    return <LoadingState message="正在加载会话…" className="flex-1" />
  if (controller.session.isError || !controller.current)
    return (
      <ErrorState
        message={controller.session.error?.message ?? '会话不存在'}
        onRetry={() => void controller.session.refetch()}
        className="flex-1"
      />
    )
  const current = controller.current
  const resumeName = resumes.data?.find((item) => item.id === current.resumeId)?.fileName
  const hasReport = Boolean(current.summaryReport)
  const assessing = controller.messages.some(
    (message) => message.role === 'user' && message.assessmentStatus === 'PENDING',
  )
  async function printReport() {
    setPrinting(true)
    try {
      await printInterviewReport()
      feedback.notify('已打开系统打印窗口', 'success')
    } catch (error) {
      feedback.notify(error instanceof Error ? error.message : '报告打印失败', 'error')
    } finally {
      setPrinting(false)
    }
  }
  return (
    <div className="flex min-h-0 flex-1 flex-col" data-slot="interview-workspace">
      <div className="workspace-active" data-slot="workspace-active">
        <WorkspaceHeader
          title={current.targetPosition}
          stage={current.currentStage}
          status={current.status}
          hasReport={hasReport}
          showingReport={controller.showReport}
          sending={controller.sending}
          finishing={controller.finishing}
          assessing={assessing}
          printing={printing}
          onFinish={controller.finish}
          onPrintReport={() => void printReport()}
          onToggleReport={controller.setShowReport}
        />
        <div
          ref={workspace}
          className="relative flex min-h-0 flex-1 flex-col overflow-hidden"
          data-slot="workspace-active-main"
        >
          {current.status === 'generating' && !hasReport ? (
            <GeneratingSurface title="AI 评估报告生成中…" hint="正在整理答题表现并生成训练建议。" />
          ) : controller.showReport && hasReport ? (
            <TranscriptScroll view="report" data-slot="workspace-report">
              <div
                className="max-w-(--layout-workspace-content-max-inline-size) flex-1"
                data-slot="report-content"
              >
                <ReportPanel source={current.summaryReport!} />
              </div>
            </TranscriptScroll>
          ) : (
            <>
              <MessageThread messages={controller.messages} />
              <div ref={composer} className="composer-overlay" data-slot="workspace-composer">
                <div className="mx-auto grid w-full max-w-(--layout-workspace-content-max-inline-size) grid-cols-1 gap-sm">
                  {controller.failedTurn ? (
                    <TurnErrorNotice
                      error={controller.failedTurn.error}
                      retrying={controller.sending}
                      onRetry={controller.retryFailedTurn}
                      onDismiss={controller.dismissFailedTurn}
                    />
                  ) : null}
                  <InterviewAnswerComposer
                    sessionId={sessionId}
                    resumeName={resumeName}
                    positionName={current.targetPosition ?? '当前岗位'}
                    modelName={frozenModelLabel(current.model, current.reasoningLevel)}
                    attachments={current.attachments ?? []}
                    jdMatched={Boolean(current.jdText?.trim())}
                    disabled={current.status === 'finished'}
                    sending={controller.sending}
                    onSend={controller.send}
                    onMessage={controller.updateMessage}
                    onRefresh={controller.refresh}
                    onError={(message) => feedback.notify(message, 'error')}
                  />
                </div>
              </div>
            </>
          )}
        </div>
      </div>
    </div>
  )
}
