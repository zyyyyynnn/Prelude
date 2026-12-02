import type { ComponentType, SVGProps } from 'react'
import { cn } from '@/shared/lib/cn'

export type IconGlyph = ComponentType<Record<string, unknown>>

export type IconProps = SVGProps<SVGSVGElement> & {
  as: IconGlyph
  size?: 'sm' | 'md' | 'lg'
}

const GLYPH_CLASS = {
  sm: 'size-(--ui-glyph-sm)',
  md: 'size-(--ui-glyph-md)',
  lg: 'size-(--ui-glyph-lg)',
} as const

export function Icon({ as: Glyph, size = 'md', className, ...rest }: IconProps) {
  return (
    <Glyph
      aria-hidden="true"
      className={cn('shrink-0', GLYPH_CLASS[size], className)}
      size="1em"
      {...rest}
    />
  )
}
