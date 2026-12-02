import { RiPencilLine } from '@remixicon/react'
import { Button, Icon } from '@/shared/ui'

export function PositionRow({
  name,
  editable = false,
  onEdit,
}: {
  name: string
  editable?: boolean
  onEdit: () => void
}) {
  return (
    <div className="row-label-end" role="listitem">
      <span className="truncate-title" data-slot="position-item-name">
        {name}
      </span>
      {editable && (
        <Button
          type="button"
          size="icon"
          variant="ghost"
          aria-label={`编辑 ${name}`}
          onClick={onEdit}
        >
          <Icon as={RiPencilLine} aria-hidden="true" />
        </Button>
      )}
    </div>
  )
}
