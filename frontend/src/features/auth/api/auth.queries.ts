import { queryOptions, useMutation, useQueryClient, useSuspenseQuery } from '@tanstack/react-query'
import type { UseMutationResult, UseSuspenseQueryResult } from '@tanstack/react-query'
import { useNavigate } from '@tanstack/react-router'
import { useCallback, useMemo } from 'react'
import { fetchMe, logout } from './auth.api'
import type { Me } from './auth.schemas'

export const meQueryKey = ['auth', 'me'] as const
export const logoutMutationKey = ['auth', 'logout'] as const

export const meQueryOptions = queryOptions({
  queryKey: meQueryKey,
  queryFn: fetchMe,
})

export function useMe(): UseSuspenseQueryResult<Me> {
  return useSuspenseQuery(meQueryOptions)
}

export function useLogout(): UseMutationResult<void, Error, void> {
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const mutation = useMutation({
    mutationKey: logoutMutationKey,
    mutationFn: logout,
    onSuccess: () => {
      queryClient.removeQueries({ queryKey: meQueryKey })
      void navigate({ to: '/logged-out' })
    },
  })
  // The mutation cache is shared by every caller, so a second click from another
  // place waits for the running sign-out instead of sending a second request.
  const mutate: typeof mutation.mutate = useCallback(
    (variables, options) => {
      if (queryClient.isMutating({ mutationKey: logoutMutationKey }) > 0) {
        return
      }
      mutation.mutate(variables, options)
    },
    [mutation, queryClient],
  )
  return useMemo(() => ({ ...mutation, mutate }), [mutation, mutate])
}
