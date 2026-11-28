import { BulkCheckAction } from '../../shared/api/generated/enums'
import { deleteCheck, pauseCheck, resumeCheck } from './api/checks.api'

export interface CheckAction {
  action: BulkCheckAction
  id: string
}

// A single row action keeps its dedicated endpoint; only bulk modes use the
// batch endpoint. The action names come from the contract.
export async function applyRow(space: string, { action, id }: CheckAction): Promise<void> {
  switch (action) {
    case BulkCheckAction.PAUSE:
      await pauseCheck(space, id)
      return
    case BulkCheckAction.RESUME:
      await resumeCheck(space, id)
      return
    case BulkCheckAction.DELETE:
      await deleteCheck(space, id)
  }
}
