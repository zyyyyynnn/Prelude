import { NavLink } from 'react-router'
import { BrandMetaballs } from '@/shared/brand/BrandMetaballs'
import { cn } from '@/shared/lib/cn'
import { ScrollRegion } from './scroll-region'
import { IconTooltip } from '@/shared/ui/overlay'
import type { ReactNode } from 'react'
import { RiSidebarFoldLine, RiSidebarUnfoldLine } from '@remixicon/react'
import { Icon } from './Icon'

export function SidebarBrand() {
  return (
    <>
      <BrandMetaballs className="size-(--ui-height-control) flex-shrink-0 rounded-full" />
      <span className="font-serif text-md font-medium text-text-primary" data-sidebar-label>
        Prelude
      </span>
    </>
  )
}

export function SidebarAction({
  label,
  icon,
  collapsed = false,
  to,
  onClick,
  tone = 'nav',
}: {
  label: string
  icon: ReactNode
  collapsed?: boolean
  to?: string
  onClick?: () => void
  tone?: 'nav' | 'primary'
}) {
  const classes = cn(
    'sidebar-action',
    tone === 'primary'
      ? 'sidebar-action-primary ui-action ui-action-primary'
      : 'ui-action ui-action-nav',
  )
  const content = (
    <>
      {icon}
      <span data-sidebar-label>{label}</span>
    </>
  )
  const body = to ? (
    <NavLink
      className={({ isActive }) => cn(classes, isActive && 'is-active')}
      to={to}
      aria-label={label}
    >
      {content}
    </NavLink>
  ) : (
    <button type="button" className={classes} aria-label={label} onClick={onClick}>
      {content}
    </button>
  )
  return collapsed ? <IconTooltip label={label}>{body}</IconTooltip> : body
}

export function SidebarToggle({
  collapsed,
  onToggle,
}: {
  collapsed: boolean
  onToggle: () => void
}) {
  const label = collapsed ? '展开侧栏' : '收起侧栏'
  return (
    <IconTooltip label={label}>
      <button
        type="button"
        className="sidebar-toggle ui-action ui-action-icon"
        aria-label={label}
        data-collapsed={collapsed ? 'true' : undefined}
        onClick={onToggle}
      >
        <span data-toggle-icon-stack aria-hidden="true">
          <Icon as={RiSidebarFoldLine} data-toggle-icon="fold" />
          <Icon as={RiSidebarUnfoldLine} data-toggle-icon="unfold" />
        </span>
      </button>
    </IconTooltip>
  )
}

export function SidebarFrame({
  collapsed,
  onToggle,
  brand,
  primary,
  footer,
  children,
}: {
  collapsed: boolean
  onToggle: () => void
  brand: ReactNode
  primary: ReactNode
  footer: ReactNode
  children: ReactNode
}) {
  return (
    <div className={cn('sidebar-frame sidebar-rail', collapsed && 'is-collapsed')}>
      <header className="flex h-(--layout-sidebar-header-block-size) shrink-0 items-center justify-between p-sm">
        <div
          className="flex items-center gap-sm overflow-hidden whitespace-nowrap"
          data-sidebar-brand
        >
          {brand}
        </div>
        <SidebarToggle collapsed={collapsed} onToggle={onToggle} />
      </header>
      <div className="flex min-h-0 flex-1 flex-col gap-md overflow-hidden p-sm">
        <div className="border-b border-border pb-md">{primary}</div>
        {children}
      </div>
      <footer className="px-sm pb-sm">{footer}</footer>
    </div>
  )
}

export function SidebarPane({
  kind,
  visible,
  children,
}: {
  kind: 'sessions' | 'rail'
  visible: boolean
  children: ReactNode
}) {
  return (
    <ScrollRegion
      className={cn('sidebar-pane', visible && 'is-visible')}
      data-kind={kind}
      focusable={kind === 'sessions' && visible}
      aria-hidden={!visible}
    >
      {children}
    </ScrollRegion>
  )
}
