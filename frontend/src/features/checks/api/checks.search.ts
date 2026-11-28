import { z } from 'zod'
import { LIST_CHECKS_QUERY_Q_MAX_LENGTH } from '../../../shared/api/generated/limits'
import type { CheckApiFilters } from './checks.api'
import { checkStateSchema, checkTypeSchema, pausedReasonSchema } from './checks.schemas'

// The URL and the API share one vocabulary: the values generated from the
// contract. An old URL may carry the same value more than once, so the first
// one wins instead of failing the whole filter.
function firstText(value: unknown): string | undefined {
  if (Array.isArray(value)) {
    return firstText(value[0])
  }
  return typeof value === 'string' ? value : undefined
}

function trimmedText(value: unknown): string | undefined {
  const text = firstText(value)?.trim()
  return text === undefined || text.length === 0 ? undefined : text
}

// A search box keeps the text the user typed (the server caps it at the
// contract limit), but a blank value is dropped.
function queryText(value: unknown): string | undefined {
  const text = firstText(value)
  if (text === undefined || text.trim().length === 0) {
    return undefined
  }
  return text.slice(0, LIST_CHECKS_QUERY_Q_MAX_LENGTH)
}

export const checksSearchSchema = z.object({
  q: z.preprocess(queryText, z.string().optional().catch(undefined)),
  state: z.preprocess(trimmedText, checkStateSchema.optional().catch(undefined)),
  type: z.preprocess(trimmedText, checkTypeSchema.optional().catch(undefined)),
  tag: z.preprocess(trimmedText, z.string().optional().catch(undefined)),
  group: z.preprocess(trimmedText, z.string().optional().catch(undefined)),
  pausedReason: z.preprocess(trimmedText, pausedReasonSchema.optional().catch(undefined)),
})

export type ChecksSearch = CheckApiFilters

function compact(search: z.infer<typeof checksSearchSchema>): ChecksSearch {
  return {
    ...(search.q === undefined ? {} : { q: search.q }),
    ...(search.state === undefined ? {} : { state: search.state }),
    ...(search.type === undefined ? {} : { type: search.type }),
    ...(search.tag === undefined ? {} : { tag: search.tag }),
    ...(search.group === undefined ? {} : { group: search.group }),
    ...(search.pausedReason === undefined ? {} : { pausedReason: search.pausedReason }),
  }
}

export function validateChecksSearch(search: unknown): ChecksSearch {
  const parsed = checksSearchSchema.safeParse(search)
  return parsed.success ? compact(parsed.data) : {}
}

export function hasActiveFilters(search: ChecksSearch): boolean {
  return Object.keys(search).length > 0
}
