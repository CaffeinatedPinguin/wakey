import { z } from 'zod'
import { TokenScope } from '../../../shared/api/generated/enums'
import type { CreateTokenResponse, ListTokensResponse } from '../../../shared/api/generated/types'
import type { ApiShape } from '../../../shared/api/apiShape'
import type { TokenRow } from '../types'

export const tokenScopeSchema = z.enum(Object.values(TokenScope))

// The contract keeps the stored fields optional; the view model fills the gaps.
export const tokenSummarySchema = z.object({
  id: z.string(),
  name: z.string(),
  scope: tokenScopeSchema,
  createdAt: z.string(),
  expiresAt: z.string().optional(),
  lastUsedAt: z.string().optional(),
  revokedAt: z.string().optional(),
}) satisfies z.ZodType<ApiShape<ListTokensResponse['items'][number]>>

export const tokensPageSchema = z.object({
  items: z.array(tokenSummarySchema),
  nextCursor: z.string().nullable(),
}) satisfies z.ZodType<ApiShape<ListTokensResponse>>

export const createTokenResponseSchema = z.object({
  secret: z.string(),
  token: tokenSummarySchema,
}) satisfies z.ZodType<ApiShape<CreateTokenResponse>>

export type TokenSummary = z.infer<typeof tokenSummarySchema>

export function toTokenRow(token: TokenSummary): TokenRow {
  return {
    id: token.id,
    name: token.name,
    scope: token.scope,
    createdAt: token.createdAt,
    expiresAt: token.expiresAt ?? null,
    lastUsedAt: token.lastUsedAt ?? null,
    revokedAt: token.revokedAt ?? null,
  }
}
