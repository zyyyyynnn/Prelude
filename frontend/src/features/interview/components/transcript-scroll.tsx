import type { ComponentPropsWithRef, ReactNode } from 'react'
import { ScrollRegion } from '@/shared/ui'

export function TranscriptScroll({
  view = 'thread',
  children,
  ...rest
}: {
  view?: 'thread' | 'report'
  children: ReactNode
} & Omit<ComponentPropsWithRef<'div'>, 'className' | 'children' | 'tabIndex'>) {
  return (
    <ScrollRegion
      gutter="gutter-stable"
      className={
        view === 'report'
          ? 'flex min-h-0 flex-1 px-(--spacing-2xl) items-start justify-center py-(--layout-print-band-block-padding)'
          : 'flex min-h-0 flex-1 px-(--spacing-2xl) flex-col gap-(--spacing-lg) pt-(--spacing-lg) pb-(--layout-composer-reserve-block-size)'
      }
      {...rest}
    >
      {children}
    </ScrollRegion>
  )
}
