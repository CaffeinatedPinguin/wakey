import {
  infiniteQueryOptions,
  queryOptions,
  useInfiniteQuery,
  useQuery,
} from '@tanstack/react-query'
import type { InfiniteData, UseInfiniteQueryResult, UseQueryResult } from '@tanstack/react-query'
import { fetchCheck, fetchCheckCounts, fetchChecks } from './checks.api'
import type { CheckApiFilters } from './checks.api'
import type { CheckPage, CheckRecord, StateCounts } from './checks.schemas'

export const checksQueryKeys = {
  all: ['checks'] as const,
  list: (slug: string, filters: CheckApiFilters) => ['checks', 'list', slug, filters] as const,
  counts: (slug: string, filters: CheckApiFilters) => ['checks', 'counts', slug, filters] as const,
  detail: (slug: string, id: string) => ['checks', 'detail', slug, id] as const,
}

function checksListQueryOptions(slug: string, filters: CheckApiFilters) {
  return infiniteQueryOptions({
    queryKey: checksQueryKeys.list(slug, filters),
    queryFn: ({ pageParam, signal }) => fetchChecks(slug, filters, pageParam, signal),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (lastPage) => lastPage.nextCursor ?? undefined,
  })
}

function checkCountsQueryOptions(slug: string, filters: CheckApiFilters) {
  return queryOptions({
    queryKey: checksQueryKeys.counts(slug, filters),
    queryFn: ({ signal }) => fetchCheckCounts(slug, filters, signal),
  })
}

function checkQueryOptions(slug: string, id: string) {
  return queryOptions({
    queryKey: checksQueryKeys.detail(slug, id),
    queryFn: ({ signal }) => fetchCheck(slug, id, signal),
  })
}

export function useChecksList(
  slug: string,
  filters: CheckApiFilters,
): UseInfiniteQueryResult<InfiniteData<CheckPage>> {
  return useInfiniteQuery(checksListQueryOptions(slug, filters))
}

export function useCheckCounts(
  slug: string,
  filters: CheckApiFilters,
): UseQueryResult<StateCounts> {
  return useQuery(checkCountsQueryOptions(slug, filters))
}

export function useCheck(slug: string, id: string): UseQueryResult<CheckRecord> {
  return useQuery(checkQueryOptions(slug, id))
}
