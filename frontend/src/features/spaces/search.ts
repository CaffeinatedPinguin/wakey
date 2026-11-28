import { z } from 'zod'
import { CREATE_SPACE_REQUEST_SLUG_PATTERN } from '../../shared/api/generated/limits'

const SLUG_PATTERN = new RegExp(CREATE_SPACE_REQUEST_SLUG_PATTERN)

export interface SpaceSearch {
  space?: string
}

const spaceSearchSchema = z.object({
  space: z.string().regex(SLUG_PATTERN).optional().catch(undefined),
})

// The current space is a search param on the panel routes. Anything that does
// not follow the slug rule is ignored, so a hand-edited URL falls back to the
// first space instead of crashing the route.
export function validateSpaceSearch(search: Record<string, unknown>): SpaceSearch {
  const parsed = spaceSearchSchema.safeParse(search)
  return parsed.success && parsed.data.space !== undefined ? { space: parsed.data.space } : {}
}
