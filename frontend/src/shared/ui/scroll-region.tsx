import type { ComponentPropsWithRef, ReactNode } from 'react'
import { cn } from '@/shared/lib/cn'

export function ScrollRegion({
  gutter,
  shell,
  className,
  children,
  focusable = true,
  ...rest
}: {
  gutter?: 'gutter-stable'
  shell?: 'workspace-page__content'
  className?: string
  children: ReactNode
  focusable?: boolean
} & Omit<ComponentPropsWithRef<'div'>, 'className' | 'children' | 'tabIndex'>) {
  return (
    <div
      className={cn('scrollable overflow-y-auto', gutter, shell, className)}
      tabIndex={focusable ? 0 : undefined}
      {...rest}
    >
      {children}
    </div>
  )
}
