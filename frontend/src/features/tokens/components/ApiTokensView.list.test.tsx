import { cleanup, fireEvent, screen, within } from '@testing-library/react'
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest'
import i18n from '../../../app/i18n'
import { formatRelativeAge } from '../../../shared/ui/format'
import { NOW, installTokensTranslations, renderTokensView, tokenRow } from '../../../test/tokens'
import { installViewport } from '../../../test/viewport'
import { TokensStatus } from '../types'

const DESKTOP_WIDTH = 1024
const MOBILE_WIDTH = 375
const EXPIRES_AT = '2026-12-10T23:59:59.999Z'
const LAST_USED_AT = '2026-12-03T11:30:00.000Z'

beforeAll(async () => {
  await installTokensTranslations()
})

beforeEach(() => {
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(NOW)
  installViewport(DESKTOP_WIDTH)
})

afterEach(async () => {
  cleanup()
  vi.useRealTimers()
  installViewport(DESKTOP_WIDTH)
  await i18n.changeLanguage('pl')
})

describe('token list', () => {
  it('the token list shows name, scope, expiry and last use', () => {
    renderTokensView({
      tokens: [tokenRow({ expiresAt: EXPIRES_AT, lastUsedAt: LAST_USED_AT })],
    })

    expect(screen.getByText('ci-deploy')).toBeDefined()
    expect(screen.getByText('Odczyt i zapis')).toBeDefined()
    expect(screen.getByText(formatRelativeAge(EXPIRES_AT, NOW, 'pl'))).toBeDefined()
    expect(screen.getByText(formatRelativeAge(LAST_USED_AT, NOW, 'pl'))).toBeDefined()
  })

  it('a revoked or expired token shows its state and offers no revoke', () => {
    renderTokensView({
      tokens: [
        tokenRow({ id: 'revoked', name: 'old-token', revokedAt: '2026-12-02T10:00:00.000Z' }),
        tokenRow({ id: 'expired', name: 'stale-token', expiresAt: '2026-12-01T00:00:00.000Z' }),
      ],
    })

    expect(screen.getByText('Unieważniony')).toBeDefined()
    expect(screen.getByText('Wygasł')).toBeDefined()
    expect(screen.queryByRole('button', { name: 'Unieważnij' })).toBeNull()
  })

  it('the token list explains the empty state and offers a new token', async () => {
    renderTokensView()

    expect(screen.getByText('Nie masz jeszcze tokenów API.')).toBeDefined()
    fireEvent.click(screen.getByRole('button', { name: 'Nowy token' }))

    expect(await screen.findByRole('dialog')).toBeDefined()
  })

  it('the token list offers a retry after an error', () => {
    const { props } = renderTokensView({ status: TokensStatus.ERROR })

    expect(screen.getByText('Nie udało się wczytać tokenów.')).toBeDefined()
    fireEvent.click(screen.getByRole('button', { name: 'Spróbuj ponownie' }))

    expect(props.actions.onRetry).toHaveBeenCalledTimes(1)
  })

  it('on mobile the tokens are cards with touch targets of 44 px', () => {
    installViewport(MOBILE_WIDTH)
    renderTokensView({ tokens: [tokenRow()] })

    expect(screen.queryByRole('table')).toBeNull()
    const card = screen.getByRole('article', { name: 'ci-deploy' })
    const revoke = within(card).getByRole('button', { name: 'Unieważnij' })
    expect(revoke.style.minHeight).toBe('var(--app-size-control-touch)')
    expect(screen.getByRole('button', { name: 'Nowy token' }).style.minHeight).toBe(
      'var(--app-size-control-touch)',
    )
  })
})

describe('token revocation', () => {
  it('revoking asks for confirmation and reports the token id', async () => {
    const { props } = renderTokensView({ tokens: [tokenRow()] })

    fireEvent.click(screen.getByRole('button', { name: 'Unieważnij' }))
    const dialog = await screen.findByRole('dialog')

    expect(within(dialog).getByText(/ci-deploy/)).toBeDefined()
    expect(props.actions.onRevoke).not.toHaveBeenCalled()

    fireEvent.click(within(dialog).getByRole('button', { name: 'Unieważnij' }))
    expect(props.actions.onRevoke).toHaveBeenCalledWith('token-1')
  })
})
