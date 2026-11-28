import type { QueryStatus } from '@tanstack/react-query'
import type { SpaceRole } from '../../shared/api/generated/enums'

export interface SpaceSummary {
  slug: string
  name: string
}

// The role of the caller in the space; whether the caller is an application
// administrator comes from the `me` query, not from the space.
export interface SpaceDetail extends SpaceSummary {
  role: SpaceRole | null
  version: number
}

export interface SpaceListState {
  spaces: readonly SpaceSummary[]
  currentSlug: string
  currentName?: string | undefined
  status: QueryStatus
  canCreate: boolean
  hasMore?: boolean
}

export interface SpaceListActions {
  onLoadMore?: (() => void) | undefined
  onSelect: (slug: string) => void
  onCreate: () => void
  onRetry: () => void
}

export const SpaceSwitcherLayout = {
  MENU: 'menu',
  SHEET: 'sheet',
} as const
export type SpaceSwitcherLayout = (typeof SpaceSwitcherLayout)[keyof typeof SpaceSwitcherLayout]
