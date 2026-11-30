import { RoseThree } from '@/shared/brand/RoseThree'
import type { ReactNode } from 'react'

export function GeneratingCard({ title, hint }: { title: ReactNode; hint: ReactNode }) {
  return (
    <div className="generating-card">
      <RoseThree className="size-(--layout-generating-rose-inline-size) text-brand" />
      <div className="grid gap-xs">
        <h2 className="generating-title">{title}</h2>
        <p className="type-body">{hint}</p>
      </div>
    </div>
  )
}

export function GeneratingSurface({ title, hint }: { title: ReactNode; hint: ReactNode }) {
  return (
    <div className="flex min-h-0 w-full flex-1 items-center justify-center bg-surface p-xl">
      <GeneratingCard title={title} hint={hint} />
    </div>
  )
}
