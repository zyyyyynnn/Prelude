import type { HTMLAttributes } from 'react'
import { cn } from '@/shared/lib/cn'

export function InsetCard({
  className,
  tone = 'default',
  children,
  ...rest
}: HTMLAttributes<HTMLElement> & { tone?: 'default' | 'error' }) {
  return (
    <article
      className={cn(
        'grid gap-sm break-inside-avoid',
        tone === 'error' ? 'inset-card-error' : 'inset-card',
        className,
      )}
      {...rest}
    >
      {children}
    </article>
  )
}
