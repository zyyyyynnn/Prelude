import { cn } from '@/shared/lib/cn'
import { Button } from './button'
import { RiRefreshLine } from '@remixicon/react'
import { Icon } from './Icon'

export function LoadingState({ message, className }: { message: string; className?: string }) {
  return (
    <div className={cn('empty-state', className)} role="status">
      {message}
    </div>
  )
}

export function EmptyState({
  message,
  title,
  className,
}: {
  message: string
  title?: string
  className?: string
}) {
  return (
    <div className={cn('empty-state', className)} data-slot="empty-state">
      {title ? <p className="type-title">{title}</p> : null}
      <p>{message}</p>
    </div>
  )
}

export function ErrorState({
  message,
  onRetry,
  retryLabel = '重新加载',
  className,
}: {
  message: string
  onRetry: () => void
  retryLabel?: string
  className?: string
}) {
  return (
    <div className={cn('empty-state', className)} data-slot="error-state">
      <p>{message}</p>
      <Button variant="secondary" onClick={onRetry}>
        <Icon as={RiRefreshLine} aria-hidden="true" />
        {retryLabel}
      </Button>
    </div>
  )
}
