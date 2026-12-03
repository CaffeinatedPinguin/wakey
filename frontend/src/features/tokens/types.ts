import type { TokenScope } from '../../shared/api/generated/enums'

export { TokenScope } from '../../shared/api/generated/enums'

export const TokensStatus = {
  LOADING: 'loading',
  READY: 'ready',
  ERROR: 'error',
} as const
export type TokensStatus = (typeof TokensStatus)[keyof typeof TokensStatus]

export interface TokenRow {
  id: string
  name: string
  scope: TokenScope
  createdAt: string
  expiresAt: string | null
  lastUsedAt: string | null
  revokedAt: string | null
}

export interface NewTokenValues {
  name: string
  scope: TokenScope
  expiresAt: string | null
}

export interface CreatedTokenSecret {
  name: string
  secret: string
}

export interface ApiTokensViewInput {
  status: TokensStatus
  tokens: TokenRow[]
  canWrite: boolean
  createdSecret: CreatedTokenSecret | null
  creating: boolean
  createError: string | null
  revokingId: string | null
  onCreate: (values: NewTokenValues) => void
  onDismissSecret: () => void
  onRevoke: (id: string) => void
  onRetry: () => void
}

export type ApiTokensViewProps = ApiTokensViewInput
