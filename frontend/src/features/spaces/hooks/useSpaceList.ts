import type { QueryStatus } from '@tanstack/react-query'
import { useSpaces } from '../api/spaces.queries'
import type { SpaceSummary } from '../spaceTypes'

type SpacesQuery = ReturnType<typeof useSpaces>

export interface SpaceList {
  spaces: readonly SpaceSummary[]
  status: QueryStatus
  hasMore: boolean
  loadMore: () => void
  retry: () => void
}

function flattenSpaces(query: SpacesQuery): SpaceSummary[] {
  return query.data?.pages.flatMap((page) => page.items) ?? []
}

export function useSpaceList(): SpaceList {
  const query = useSpaces()

  return {
    spaces: flattenSpaces(query),
    status: query.status,
    hasMore: query.hasNextPage,
    loadMore: () => {
      void query.fetchNextPage()
    },
    retry: () => {
      void query.refetch()
    },
  }
}
