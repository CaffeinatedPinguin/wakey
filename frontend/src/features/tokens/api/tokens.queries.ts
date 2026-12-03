import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { QueryClient, UseMutationResult, UseQueryResult } from '@tanstack/react-query'
import { createToken, listTokens, revokeToken } from './tokens.api'
import type { CreatedTokenSecret, NewTokenValues, TokenRow } from '../types'

const TOKENS_KEY = 'tokens'

export const tokensQueryKeys = {
  space: (slug: string) => [TOKENS_KEY, 'bySpace', slug] as const,
}

function invalidateTokens(queryClient: QueryClient, slug: string): void {
  void queryClient.invalidateQueries({ queryKey: tokensQueryKeys.space(slug) })
}

function tokensQueryOptions(slug: string) {
  return queryOptions({
    queryKey: tokensQueryKeys.space(slug),
    queryFn: ({ signal }) => listTokens(slug, signal),
  })
}

export function useTokens(slug: string): UseQueryResult<TokenRow[]> {
  return useQuery(tokensQueryOptions(slug))
}

export function useCreateToken(
  slug: string,
): UseMutationResult<CreatedTokenSecret, Error, NewTokenValues> {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (values: NewTokenValues) => createToken(slug, values),
    // The secret lives only as long as this mutation is observed and is cleared
    // with reset() on close or a space change.
    gcTime: 0,
    onSuccess: () => {
      invalidateTokens(queryClient, slug)
    },
  })
}

export function useRevokeToken(slug: string): UseMutationResult<void, Error, string> {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) => revokeToken(slug, id),
    onSuccess: () => {
      invalidateTokens(queryClient, slug)
    },
  })
}
