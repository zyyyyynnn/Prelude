import { Button as ButtonPrimitive } from '@base-ui/react/button'
import type { ComponentProps, ReactNode } from 'react'
import { cn } from '@/shared/lib/cn'

export function Button({
  className,
  variant = 'primary',
  size = 'default',
  shape,
  loading = false,
  pressed,
  children,
  held,
  disabled,
  ...props
}: ComponentProps<typeof ButtonPrimitive> & {
  variant?: 'primary' | 'secondary' | 'ghost' | 'danger'
  size?: 'default' | 'icon'
  shape?: 'action' | 'hold'
  loading?: boolean
  pressed?: boolean
  held?: ReactNode
}) {
  const variantClasses = {
    primary: 'ui-button--primary',
    secondary: 'ui-button--secondary',
    ghost: 'ui-button--ghost',
    danger: 'ui-button--danger',
  } as const

  return (
    <ButtonPrimitive
      data-slot="button"
      className={cn(
        'ui-button',
        variantClasses[variant],
        size === 'icon' && 'ui-button--icon',
        shape === 'action' && 'ui-button--action',
        shape === 'hold' && 'ui-button--hold',
        'ui-action',
        className,
      )}
      disabled={disabled || loading}
      aria-busy={loading || undefined}
      data-loading={loading || undefined}
      data-pressed={pressed || undefined}
      aria-pressed={pressed}
      {...props}
    >
      {loading && <span className="ui-button__spinner" aria-hidden="true" />}
      <span className="ui-button__content">
        {shape === 'hold' ? (
          <>
            <span className="ui-button__label">{children}</span>
            {held}
          </>
        ) : (
          children
        )}
      </span>
    </ButtonPrimitive>
  )
}
