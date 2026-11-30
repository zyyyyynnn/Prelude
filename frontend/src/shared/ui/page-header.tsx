import type { ReactNode } from 'react'
import { IconTooltip } from './overlay'

export function PageHeader({ title, actions }: { title: string; actions?: ReactNode }) {
  return (
    <header className="workspace-header" data-slot="page-header">
      <div className="workspace-header__main">
        <div className="workspace-header__title-area">
          <IconTooltip label={title}>
            <h1 className="workspace-header__title max-w-full" aria-label={title}>
              {title}
            </h1>
          </IconTooltip>
        </div>
        {actions ? (
          <div className="flex shrink-0 items-center gap-lg" data-slot="page-header-actions">
            {actions}
          </div>
        ) : null}
      </div>
    </header>
  )
}
