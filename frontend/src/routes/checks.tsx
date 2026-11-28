import { createRoute, redirect } from '@tanstack/react-router'
import { ChecksPage, validateChecksSearch } from '../features/checks'
import type { ChecksSearch } from '../features/checks'
import { panelRoute } from './panel'

function hasUnknownKey(search: unknown, clean: ChecksSearch): boolean {
  if (typeof search !== 'object' || search === null) {
    return false
  }
  return Object.keys(search).some((key) => key !== 'space' && !(key in clean))
}

export const checksRoute = createRoute({
  getParentRoute: () => panelRoute,
  path: '/checks',
  validateSearch: validateChecksSearch,
  beforeLoad: ({ location }) => {
    const clean = validateChecksSearch(location.search)
    if (hasUnknownKey(location.search, clean)) {
      redirect({ to: '/checks', search: clean, replace: true, throw: true })
    }
  },
  component: ChecksPage,
})
