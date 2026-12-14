import { z } from 'zod'
import type { ListMySessionsResponse } from '../../../shared/api/generated/types'
import type { ApiShape } from '../../../shared/api/apiShape'
import type { SessionRow } from '../types'

export const sessionSchema = z.object({
  id: z.string(),
  createdAt: z.string(),
  lastUsedAt: z.string(),
  expiresAt: z.string(),
  current: z.boolean(),
}) satisfies z.ZodType<ApiShape<ListMySessionsResponse[number]>>

export type SessionSummary = z.infer<typeof sessionSchema>

export function toSessionRow(session: SessionSummary): SessionRow {
  return {
    id: session.id,
    createdAt: session.createdAt,
    lastUsedAt: session.lastUsedAt,
    expiresAt: session.expiresAt,
    current: session.current,
  }
}
