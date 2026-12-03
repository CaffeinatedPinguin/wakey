import type { RenderResult } from '@testing-library/react'
import { vi } from 'vitest'
import i18n from '../app/i18n'
import { ApiTokensView } from '../features/tokens'
import { resources as tokensResources } from '../features/tokens/i18n'
import { TokenScope, TokensStatus } from '../features/tokens/types'
import type {
  ApiTokensViewActions,
  ApiTokensViewProps,
  CreatedTokenSecret,
  NewTokenValues,
  TokenCreateState,
  TokenRevokeState,
  TokenRow,
} from '../features/tokens/types'
import { renderWithProviders } from './providers'

export const NOW = new Date('2026-12-03T12:00:00.000Z')

export function tokenRow(overrides: Partial<TokenRow> = {}): TokenRow {
  return {
    id: 'token-1',
    name: 'ci-deploy',
    scope: TokenScope.WRITE,
    createdAt: '2026-12-01T09:00:00.000Z',
    expiresAt: null,
    lastUsedAt: null,
    revokedAt: null,
    ...overrides,
  }
}

export interface TokensViewOverrides {
  status?: TokensStatus
  tokens?: TokenRow[]
  canWrite?: boolean
  createdSecret?: CreatedTokenSecret | null
  create?: Partial<TokenCreateState>
  revoke?: Partial<TokenRevokeState>
  actions?: Partial<ApiTokensViewActions>
}

export function tokensViewProps(overrides: TokensViewOverrides = {}): ApiTokensViewProps {
  return {
    status: overrides.status ?? TokensStatus.READY,
    tokens: overrides.tokens ?? [],
    canWrite: overrides.canWrite ?? true,
    createdSecret: overrides.createdSecret ?? null,
    create: { creating: false, error: null, ...overrides.create },
    revoke: { revokingId: null, error: null, ...overrides.revoke },
    actions: {
      onCreate: vi.fn<(values: NewTokenValues) => void>(),
      onDismissSecret: vi.fn(),
      onRevoke: vi.fn<(id: string) => void>(),
      onRetry: vi.fn(),
      ...overrides.actions,
    },
  }
}

export function renderTokensView(overrides: TokensViewOverrides = {}): {
  props: ApiTokensViewProps
  view: RenderResult
} {
  const props = tokensViewProps(overrides)
  const view = renderWithProviders(<ApiTokensView {...props} />)
  return { props, view }
}

export async function installTokensTranslations(): Promise<void> {
  i18n.addResourceBundle('pl', 'translation', tokensResources.pl, true, true)
  i18n.addResourceBundle('en', 'translation', tokensResources.en, true, true)
  await i18n.changeLanguage('pl')
}
