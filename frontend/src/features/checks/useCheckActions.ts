import { notifications } from '@mantine/notifications'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import type { UseMutationResult } from '@tanstack/react-query'
import type { TFunction } from 'i18next'
import { useTranslation } from 'react-i18next'
import { apiErrorMessage } from '../../shared/api/formErrors'
import { checksQueryKeys } from './api/checks.queries'
import { applyRow } from './rowActions'
import type { CheckAction } from './rowActions'

export function showActionError(t: TFunction, error: unknown): void {
  notifications.show({ color: 'red', message: apiErrorMessage(t, error) })
}

// One mutation serves row actions on the list and the details page. A 401 goes
// to the shared MutationCache handleError, so the login screen is not a screen
// concern, and `isPending` is the only busy state.
export function useCheckActionMutation(space: string): UseMutationResult<void, Error, CheckAction> {
  const { t } = useTranslation()
  const queryClient = useQueryClient()
  return useMutation({
    mutationKey: ['checks', 'action'],
    mutationFn: (variables: CheckAction) => applyRow(space, variables),
    onError: (error) => {
      showActionError(t, error)
    },
    onSettled: () => {
      void queryClient.invalidateQueries({ queryKey: checksQueryKeys.all })
    },
  })
}
