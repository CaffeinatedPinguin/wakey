import type { RenderResult } from '@testing-library/react'
import { vi } from 'vitest'
import i18n from '../app/i18n'
import { ApiTokensView } from '../features/tokens'
import { tokensResources } from '../features/tokens/translations'
import { TokenScope, TokensStatus } from '../features/tokens/types'
import type { ApiTokensViewInput, TokenRow } from '../features/tokens/types'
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

export function tokensViewProps(overrides: Partial<ApiTokensViewInput> = {}): ApiTokensViewInput {
  return {
    status: TokensStatus.READY,
    tokens: [],
    canWrite: true,
    createdSecret: null,
    creating: false,
    createError: null,
    revokingId: null,
    onCreate: vi.fn(),
    onDismissSecret: vi.fn(),
    onRevoke: vi.fn(),
    onRetry: vi.fn(),
    ...overrides,
  }
}

export function renderTokensView(overrides: Partial<ApiTokensViewInput> = {}): {
  props: ApiTokensViewInput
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
