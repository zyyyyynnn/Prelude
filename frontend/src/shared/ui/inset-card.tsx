import type { HTMLAttributes } from 'react'
import { cn } from '@/shared/lib/cn'

export function InsetCard({ className, children, ...rest }: HTMLAttributes<HTMLElement>) {
  return (
    <article className={cn('grid gap-sm break-inside-avoid inset-card', className)} {...rest}>
      {children}
    </article>
  )
}
