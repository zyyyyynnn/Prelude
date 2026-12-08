import {
  EmptyState,
  Icon,
  SidebarAction,
  SidebarBrand,
  SidebarFrame,
  SidebarPane,
} from '@/shared/ui'
import { useState, useSyncExternalStore } from 'react'
import { RiAddLine, RiBarChartLine, RiSettings3Line, RiSideBarLine } from '@remixicon/react'
import { Outlet, useNavigate } from 'react-router'
import { SessionGroup, SessionGroupLabel } from '@/features/interview/session-list'
import { useSessionList } from '@/features/interview/use-session-list'
import { useSettings } from '@/features/settings'

const UNSUPPORTED_VIEWPORT_QUERY = '(max-width: 720px)'

function subscribeUnsupportedViewport(onChange: () => void) {
  const query = window.matchMedia(UNSUPPORTED_VIEWPORT_QUERY)
  query.addEventListener('change', onChange)
  return () => query.removeEventListener('change', onChange)
}

function unsupportedViewport() {
  return window.matchMedia(UNSUPPORTED_VIEWPORT_QUERY).matches
}

export function AppShell() {
  const { openSettings } = useSettings()
  const unsupported = useSyncExternalStore(
    subscribeUnsupportedViewport,
    unsupportedViewport,
    () => false,
  )
  if (unsupported) {
    return (
      <div className="app-layout">
        <main className="app-layout__main" data-slot="unsupported-viewport">
          <EmptyState
            message="当前窗口过窄，无法完整显示面试工作区。请将窗口宽度调整到 721px 以上后继续。"
            className="flex-1"
          />
        </main>
      </div>
    )
  }
  return (
    <div className="app-layout">
      <Sidebar onOpenSettings={() => openSettings()} />
      <main className="app-layout__main">
        <Outlet />
      </main>
    </div>
  )
}

function Sidebar({ onOpenSettings }: { onOpenSettings: () => void }) {
  const [collapsed, setCollapsed] = useState(false)
  const navigate = useNavigate()
  const { groups, isPending } = useSessionList()

  const startNewInterview = () => void navigate('/interview')

  return (
    <aside className="app-sidebar">
      <SidebarFrame
        collapsed={collapsed}
        onToggle={() => setCollapsed((value) => !value)}
        brand={<SidebarBrand />}
        primary={
          <SidebarAction
            collapsed={collapsed}
            label="开始新面试"
            icon={<Icon as={RiAddLine} />}
            tone="primary"
            onClick={startNewInterview}
          />
        }
        footer={
          <SidebarAction
            collapsed={collapsed}
            label="设置"
            icon={<Icon as={RiSettings3Line} />}
            onClick={onOpenSettings}
          />
        }
      >
        <div className="relative min-h-0 min-w-0 flex-1 overflow-hidden">
          <SidebarPane kind="sessions" visible={!collapsed}>
            {isPending && <SessionGroupLabel>正在加载会话</SessionGroupLabel>}
            {!isPending &&
              groups.map((group) => (
                <SessionGroup
                  key={group.label}
                  label={group.label}
                  emptyLabel="暂无会话"
                  rows={group.rows}
                />
              ))}
          </SidebarPane>

          <SidebarPane kind="rail" visible={collapsed}>
            <SidebarAction
              collapsed
              label="面试"
              to="/interview"
              icon={<Icon as={RiSideBarLine} />}
            />
          </SidebarPane>
        </div>

        <nav className="flex flex-col gap-sm" aria-label="工作区工具">
          <SidebarAction
            collapsed={collapsed}
            label="数据看板"
            to="/analytics"
            icon={<Icon as={RiBarChartLine} />}
          />
        </nav>
      </SidebarFrame>
    </aside>
  )
}
