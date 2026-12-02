import type { HTMLAttributes } from 'react'
import { cn } from '@/shared/lib/cn'

const CARD_STACK = {
  sm: 'gap-sm',
  lg: 'gap-lg',
} as const

export function Card({
  stack = 'sm',
  className,
  children,
  ...rest
}: { stack?: keyof typeof CARD_STACK } & HTMLAttributes<HTMLElement>) {
  return (
    <section
      className={cn(
        'grid rounded-lg border border-border bg-surface p-lg elevated-whisper',
        CARD_STACK[stack],
        className,
      )}
      {...rest}
    >
      {children}
    </section>
  )
}
