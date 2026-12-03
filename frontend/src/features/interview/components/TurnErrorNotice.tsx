import { RiCloseLine, RiErrorWarningLine } from '@remixicon/react'
import { Button, Icon, InsetCard } from '@/shared/ui'

export function TurnErrorNotice({
  error,
  retrying,
  onRetry,
  onDismiss,
}: {
  error: string
  retrying: boolean
  onRetry: () => void
  onDismiss: () => void
}) {
  return (
    <InsetCard tone="error" role="alert" data-slot="turn-error">
      <div className="flex flex-wrap items-start gap-sm">
        <span className="type-caption-error mt-0.5 inline-flex">
          <Icon as={RiErrorWarningLine} aria-hidden="true" />
        </span>
        <div className="grid min-w-0 flex-1 gap-xs">
          <p className="type-subtitle">本轮回答未完成</p>
          <p className="type-meta break-words">{error}</p>
        </div>
        <div className="ms-auto flex shrink-0 items-center gap-sm">
          <Button variant="secondary" loading={retrying} onClick={onRetry}>
            重试本轮回答
          </Button>
          <Button variant="ghost" size="icon" aria-label="关闭回答错误提示" onClick={onDismiss}>
            <Icon as={RiCloseLine} aria-hidden="true" />
          </Button>
        </div>
      </div>
    </InsetCard>
  )
}
