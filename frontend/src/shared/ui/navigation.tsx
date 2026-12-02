import type { ReactNode } from 'react'
import { cn } from '@/shared/lib/cn'

export function NavItem({
  label,
  icon,
  active = false,
  tone = 'nav',
  onClick,
}: {
  label: string
  icon: ReactNode
  active?: boolean
  tone?: 'nav' | 'danger'
  onClick?: () => void
}) {
  return (
    <button
      type="button"
      className={cn(
        'nav-item',
        tone === 'danger'
          ? 'nav-item-danger ui-action ui-action-danger'
          : 'ui-action ui-action-nav',
        active && 'is-active',
      )}
      aria-current={active ? 'page' : undefined}
      onClick={onClick}
    >
      {icon}
      {label}
    </button>
  )
}
