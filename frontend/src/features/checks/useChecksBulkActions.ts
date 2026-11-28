import { notifications } from '@mantine/notifications'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import type { TFunction } from 'i18next'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ApiException } from '../../shared/api/apiException'
import { BulkCheckAction, ErrorCode } from '../../shared/api/generated/enums'
import type { BulkChecksRequest } from '../../shared/api/generated/types'
import { bulkChecks } from './api/checks.api'
import type { CheckApiFilters } from './api/checks.api'
import { checksQueryKeys } from './api/checks.queries'
import { SelectionMode } from './list/types'
import type { SelectionState } from './list/types'
import { showActionError, useCheckActionMutation } from './useCheckActions'

export type DeleteConfirmation = (count: number, run: () => void) => void

export interface ChecksBulkActions {
  onBulkAction: (action: BulkCheckAction, selection: SelectionState) => void
  onRowAction: (id: string, action: BulkCheckAction) => void
  message: string | null
  running: boolean
}

export interface UseChecksBulkActionsOptions {
  space: string
  filters: CheckApiFilters
  totalCount: number
  onFinished: () => void
  confirmDelete: DeleteConfirmation
}

function requestOf(
  action: BulkCheckAction,
  selection: SelectionState,
  filters: CheckApiFilters,
  expectedCount: number,
): BulkChecksRequest {
  if (selection.mode === SelectionMode.ALL) {
    return { action, filter: filters, expectedCount }
  }
  return { action, ids: selection.ids }
}

function deleteCount(selection: SelectionState, totalCount: number): number {
  return selection.mode === SelectionMode.ALL ? totalCount : selection.ids.length
}

function showBulkError(t: TFunction, error: unknown): void {
  if (error instanceof ApiException && error.code === ErrorCode.BULK_COUNT_CHANGED) {
    notifications.show({
      color: 'red',
      message: t('errors.bulk_count_changed', {
        expected: error.params.expected,
        actual: error.params.actual,
      }),
    })
    return
  }
  showActionError(t, error)
}

function useBulkMutation(space: string, onFinished: () => void) {
  const { t } = useTranslation()
  const queryClient = useQueryClient()
  const [message, setMessage] = useState<string | null>(null)
  const mutation = useMutation({
    mutationFn: (request: BulkChecksRequest) => bulkChecks(space, request),
    onSuccess: (result) => {
      setMessage(t('checks.page.bulkAffected', { count: result.affected }))
      onFinished()
    },
    onError: (error) => {
      showBulkError(t, error)
    },
    onSettled: () => {
      void queryClient.invalidateQueries({ queryKey: checksQueryKeys.all })
    },
  })

  function start(request: BulkChecksRequest): void {
    setMessage(null)
    mutation.mutate(request)
  }

  return { message, running: mutation.isPending, start }
}

export function useChecksBulkActions({
  space,
  filters,
  totalCount,
  onFinished,
  confirmDelete,
}: UseChecksBulkActionsOptions): ChecksBulkActions {
  const bulk = useBulkMutation(space, onFinished)
  const rowAction = useCheckActionMutation(space)

  function onBulkAction(action: BulkCheckAction, selection: SelectionState): void {
    const count = deleteCount(selection, totalCount)
    const request = requestOf(action, selection, filters, count)
    if (action === BulkCheckAction.DELETE) {
      confirmDelete(count, () => {
        bulk.start(request)
      })
      return
    }
    bulk.start(request)
  }

  function onRowAction(id: string, action: BulkCheckAction): void {
    if (bulk.running) {
      return
    }
    rowAction.mutate({ action, id })
  }

  return {
    onBulkAction,
    onRowAction,
    message: bulk.message,
    running: bulk.running,
  }
}
