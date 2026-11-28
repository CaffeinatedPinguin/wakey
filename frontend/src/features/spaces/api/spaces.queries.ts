import {
  infiniteQueryOptions,
  queryOptions,
  skipToken,
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query'
import type {
  InfiniteData,
  UseInfiniteQueryResult,
  UseMutationResult,
  UseQueryResult,
} from '@tanstack/react-query'
import type { SpaceDetail, SpaceSummary } from '../spaceTypes'
import { createSpace, fetchSpace, fetchSpaces } from './spaces.api'
import type { SpacesPage } from './spaces.api'
import type { CreateSpaceRequest } from '../../../shared/api/generated/types'

export const spacesQueryKeys = {
  all: ['spaces'] as const,
  list: ['spaces', 'list'] as const,
  detail: (slug: string) => ['spaces', 'detail', slug] as const,
}

export const spacesListQueryOptions = infiniteQueryOptions({
  queryKey: spacesQueryKeys.list,
  queryFn: ({ pageParam, signal }) => fetchSpaces(pageParam, signal),
  initialPageParam: undefined as string | undefined,
  getNextPageParam: (lastPage) => lastPage.nextCursor ?? undefined,
  // The panel asks for the list before the first render; a failed request must
  // stay visible with its retry action instead of being repeated on mount.
  retryOnMount: false,
})

export function firstSpaceSlug(pages: InfiniteData<SpacesPage> | undefined): string | undefined {
  return pages?.pages[0]?.items[0]?.slug
}

export function useSpaces(): UseInfiniteQueryResult<InfiniteData<SpacesPage>> {
  return useInfiniteQuery(spacesListQueryOptions)
}

function spaceQueryOptions(slug: string | undefined) {
  return queryOptions({
    queryKey: spacesQueryKeys.detail(slug ?? ''),
    queryFn: slug === undefined ? skipToken : ({ signal }) => fetchSpace(slug, signal),
  })
}

export function useSpace(slug: string | undefined): UseQueryResult<SpaceDetail> {
  return useQuery(spaceQueryOptions(slug))
}

export function useCreateSpace(): UseMutationResult<SpaceSummary, Error, CreateSpaceRequest> {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: createSpace,
    onSuccess: () => {
      // A just-created space can be the requested slug whose detail query is in
      // the 404 state, so invalidate the whole prefix instead of only the list.
      void queryClient.invalidateQueries({ queryKey: spacesQueryKeys.all })
    },
  })
}
