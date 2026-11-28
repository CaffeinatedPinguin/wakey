import type { QueryStatus } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { stateFacets, toCheckRow, totalFromCounts } from './api/checks.adapters'
import type { CheckApiFilters } from './api/checks.api'
import { useCheckCounts, useChecksList } from './api/checks.queries'
import { hasActiveFilters } from './api/checks.search'
import type { ChecksSearch } from './api/checks.search'
import type { CheckRowData, ListFilters, StateFacets } from './list/types'

export interface ChecksPageData {
  rows: CheckRowData[]
  facets: StateFacets
  filters: ListFilters
  status: QueryStatus
  hasActiveFilters: boolean
  totalCount: number
  hasNextPage: boolean
  apiFilters: CheckApiFilters
  loadMore: () => void
  retry: () => void
}

function flattenRows(query: ReturnType<typeof useChecksList>): CheckRowData[] {
  const pages = query.data?.pages ?? []
  return pages.flatMap((page) => page.items.map(toCheckRow))
}

export function useChecksData(space: string, search: ChecksSearch): ChecksPageData {
  const { t } = useTranslation()
  const filters = search
  const list = useChecksList(space, filters)
  const counts = useCheckCounts(space, filters)
  const rows = flattenRows(list)
  const totalCount = totalFromCounts(counts.data) ?? rows.length
  const facets = stateFacets(counts.data, (state) => t(`common.state.${state}`))
  const reload = list.refetch
  return {
    rows,
    facets,
    filters,
    status: list.status,
    hasActiveFilters: hasActiveFilters(filters),
    totalCount,
    hasNextPage: list.hasNextPage,
    apiFilters: filters,
    loadMore: () => {
      void list.fetchNextPage()
    },
    retry: () => {
      void reload()
    },
  }
}
