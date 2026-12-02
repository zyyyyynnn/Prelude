import { Input as InputPrimitive } from '@base-ui/react/input'
import {
  Fragment,
  type InputHTMLAttributes,
  type ReactNode,
  type TextareaHTMLAttributes,
} from 'react'
import { cn } from '@/shared/lib/cn'
import { IconTooltip } from '@/shared/ui/overlay'

export function Input({ className, ...props }: InputHTMLAttributes<HTMLInputElement>) {
  return (
    <InputPrimitive
      data-slot="input"
      className={cn('ui-input', 'ui-field-control', className)}
      {...props}
    />
  )
}
export function Textarea({ className, ...props }: TextareaHTMLAttributes<HTMLTextAreaElement>) {
  return (
    <textarea
      data-slot="textarea"
      className={cn('ui-textarea', 'ui-field-control', className)}
      {...props}
    />
  )
}
export function Field({
  label,
  htmlFor,
  hint,
  error,
  children,
}: {
  label: string
  htmlFor: string
  hint?: string
  error?: string
  children: ReactNode
}) {
  return (
    <div className="grid gap-sm" data-slot="field">
      <label className="type-label" data-slot="field-label" htmlFor={htmlFor}>
        {label}
      </label>
      {children}
      {error ? (
        <span className="field-error" data-slot="field-error">
          {error}
        </span>
      ) : hint ? (
        <span className="type-meta" data-slot="field-description">
          {hint}
        </span>
      ) : null}
    </div>
  )
}

export function FieldActions({
  actions,
  children,
}: {
  actions: [ReactNode] | [ReactNode, ReactNode]
  children: ReactNode
}) {
  return (
    <div
      className={actions.length === 1 ? 'field-actions-1' : 'field-actions-2'}
      data-slot="field-actions"
    >
      {children}
      <div className="absolute inset-y-0 inset-e-(--ui-control-inset) flex items-center">
        {actions.map((action, index) => (
          <Fragment key={index}>{action}</Fragment>
        ))}
      </div>
    </div>
  )
}

export function FieldAction({
  label,
  icon,
  onClick,
}: {
  label: string
  icon: ReactNode
  onClick: () => void
}) {
  return (
    <IconTooltip label={label}>
      <button
        type="button"
        className="field-action ui-action ui-action-icon"
        aria-label={label}
        onClick={onClick}
      >
        {icon}
      </button>
    </IconTooltip>
  )
}
