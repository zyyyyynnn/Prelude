import { NavItem } from '@/shared/ui'
import type { ReactNode } from 'react'

export function SettingsNavigation<TSection extends string>({
  items,
  active,
  onSelect,
  danger,
}: {
  items: ReadonlyArray<{ key: TSection; label: string; icon: ReactNode }>
  active: TSection
  onSelect: (key: TSection) => void
  danger: { label: string; icon: ReactNode; onSelect: () => void }
}) {
  return (
    <aside
      className="flex w-(--layout-nav-inline-size) flex-col border-e border-e-border py-md"
      data-slot="settings-sidebar"
    >
      <nav className="flex flex-1 flex-col gap-sm px-sm" aria-label="设置分类">
        {items.map(({ key, label, icon }) => (
          <NavItem
            key={key}
            active={key === active}
            icon={icon}
            label={label}
            onClick={() => onSelect(key)}
          />
        ))}
      </nav>
      <div className="mt-auto px-sm pt-md">
        <NavItem label={danger.label} tone="danger" icon={danger.icon} onClick={danger.onSelect} />
      </div>
    </aside>
  )
}
