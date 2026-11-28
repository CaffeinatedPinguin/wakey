import type { CheckState, CheckType } from '../../../shared/api/generated/enums'
import type { StatusState } from '../../../shared/ui'
import type { ChecksSearch } from '../api/checks.search'

export const SelectionMode = {
  NONE: 'none',
  PAGE: 'page',
  ALL: 'all',
} as const
export type SelectionMode = (typeof SelectionMode)[keyof typeof SelectionMode]

export interface CheckRowData {
  id: string
  name: string
  target: string
  type: CheckType
  state: StatusState
  lastResultAt: string | null
  intervalSeconds: number
  group?: string
  tags: string[]
}

export interface FacetOption<Value extends string = string> {
  value: Value
  label: string
  count: number
}

// The URL, the API query and the list all read one filter shape with single
// values; the state facet carries contract values, so a choice stays typed.
export type ListFilters = ChecksSearch

export type StateFacets = FacetOption<CheckState>[]

export interface SelectionState {
  mode: SelectionMode
  ids: string[]
}
