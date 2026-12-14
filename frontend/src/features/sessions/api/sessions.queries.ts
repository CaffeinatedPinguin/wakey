import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { QueryClient, UseMutationResult, UseQueryResult } from '@tanstack/react-query'
import { listMySessions, revokeMyOtherSessions, revokeMySession } from './sessions.api'
import type { SessionRow } from '../types'

const SESSIONS_KEY = 'sessions'

export const sessionsQueryKeys = {
  mine: [SESSIONS_KEY, 'mine'] as const,
}

const sessionsQuery = queryOptions({
  queryKey: sessionsQueryKeys.mine,
  queryFn: ({ signal }) => listMySessions(signal),
})

function invalidateSessions(queryClient: QueryClient): void {
  void queryClient.invalidateQueries({ queryKey: sessionsQueryKeys.mine })
}

export function useMySessions(): UseQueryResult<SessionRow[]> {
  return useQuery(sessionsQuery)
}

export function useRevokeMySession(): UseMutationResult<void, Error, string> {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) => revokeMySession(id),
    onSuccess: () => {
      invalidateSessions(queryClient)
    },
  })
}

export function useRevokeMyOtherSessions(): UseMutationResult<void, Error, void> {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () => revokeMyOtherSessions(),
    onSuccess: () => {
      invalidateSessions(queryClient)
    },
  })
}
