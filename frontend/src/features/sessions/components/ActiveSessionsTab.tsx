import type { TFunction } from 'i18next'
import type { ReactElement } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { apiErrorMessage } from '../../../shared/api/formErrors'
import {
  sessionsQueryKeys,
  useMySessions,
  useRevokeMyOtherSessions,
  useRevokeMySession,
} from '../api/sessions.queries'
import { SessionsStatus } from '../types'
import { ActiveSessionsView } from './ActiveSessionsView'

function listStatus(isPending: boolean, isError: boolean): SessionsStatus {
  if (isPending) {
    return SessionsStatus.Loading
  }
  return isError ? SessionsStatus.Error : SessionsStatus.Ready
}

function errorText(t: TFunction, error: Error | null): string | null {
  return error === null ? null : apiErrorMessage(t, error)
}

export function ActiveSessionsTab(): ReactElement {
  const { t } = useTranslation()
  const sessions = useMySessions()
  const end = useRevokeMySession()
  const endOthers = useRevokeMyOtherSessions()
  const queryClient = useQueryClient()
  const actionError = errorText(t, end.error ?? endOthers.error)

  return (
    <ActiveSessionsView
      status={listStatus(sessions.isPending, sessions.isError)}
      sessions={sessions.data ?? []}
      endingId={end.isPending ? end.variables : null}
      endingOthers={endOthers.isPending}
      actionError={actionError}
      onEnd={(id) => {
        end.mutate(id)
      }}
      onEndOthers={() => {
        endOthers.mutate()
      }}
      onRetry={() => {
        void queryClient.invalidateQueries({ queryKey: sessionsQueryKeys.mine })
      }}
    />
  )
}
