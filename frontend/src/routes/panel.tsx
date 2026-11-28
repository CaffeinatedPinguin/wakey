import { createRoute, redirect, retainSearchParams } from '@tanstack/react-router'
import { PanelShell } from '../app/shell/PanelShell'
import { meQueryOptions } from '../features/auth'
import { firstSpaceSlug, spacesListQueryOptions, validateSpaceSearch } from '../features/spaces'
import { isUnauthorizedException } from '../shared/api/client'
import { rootRoute } from './__root'

export const panelRoute = createRoute({
  getParentRoute: () => rootRoute,
  id: 'panel',
  validateSearch: validateSpaceSearch,
  search: {
    middlewares: [retainSearchParams(['space'])],
  },
  beforeLoad: async ({ context, location, search }) => {
    try {
      await context.queryClient.query({ ...meQueryOptions, staleTime: 'static' })
    } catch (error) {
      if (isUnauthorizedException(error)) {
        redirect({ to: '/login', throw: true })
      }
      throw error
    }
    // The list is only needed to fill a missing space; a space already in the
    // URL skips the request. A failed list must not hide the panel: the shell
    // shows its own state for an unknown or missing space.
    if (search.space !== undefined) {
      return
    }
    let first: string | undefined
    try {
      const spaces = await context.queryClient.infiniteQuery(spacesListQueryOptions)
      first = firstSpaceSlug(spaces)
    } catch {
      return
    }
    if (first !== undefined) {
      redirect({
        to: location.pathname,
        search: (previous) => ({ ...previous, space: first }),
        replace: true,
        throw: true,
      })
    }
  },
  component: PanelShell,
})
