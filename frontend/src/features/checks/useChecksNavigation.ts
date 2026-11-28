import { useNavigate } from '@tanstack/react-router'
import type { ChecksSearch } from './api/checks.search'

export interface ChecksNavigation {
  onFiltersChange: (filters: ChecksSearch) => void
  onClearFilters: () => void
}

export function useChecksNavigation(): ChecksNavigation {
  const navigate = useNavigate()

  function go(next: ChecksSearch): void {
    // The panel middleware keeps the space, so the list filters are the only
    // thing this navigation changes.
    void navigate({ to: '/checks', search: next })
  }

  return {
    onFiltersChange: go,
    onClearFilters: () => {
      go({})
    },
  }
}
