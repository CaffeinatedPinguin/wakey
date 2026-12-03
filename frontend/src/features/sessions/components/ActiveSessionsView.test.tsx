import { cleanup, fireEvent, screen, within } from '@testing-library/react'
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest'
import i18n from '../../../app/i18n'
import { coreTokens } from '../../../shared/theme'
import { renderWithProviders } from '../../../test/providers'
import { installViewport } from '../../../test/viewport'
import { resources as sessionsResources } from '../i18n'
import { SessionsStatus } from '../types'
import type { ActiveSessionsViewProps, SessionRow } from '../types'
import { ActiveSessionsView } from './ActiveSessionsView'

const DESKTOP_WIDTH = 1024
const MOBILE_WIDTH = 375
const PIXELS_PER_REM = 16
const NOW = Date.now()
const MINUTE = 60_000
const HOUR = 60 * MINUTE

const currentSession: SessionRow = {
  id: 's1',
  createdAt: new Date(NOW - 2 * HOUR).toISOString(),
  lastUsedAt: new Date(NOW - 5 * MINUTE).toISOString(),
  expiresAt: new Date(NOW + 24 * HOUR).toISOString(),
  current: true,
}

const otherSession: SessionRow = {
  id: 's2',
  createdAt: new Date(NOW - 26 * HOUR).toISOString(),
  lastUsedAt: new Date(NOW - 3 * HOUR).toISOString(),
  expiresAt: new Date(NOW + 20 * HOUR).toISOString(),
  current: false,
}

const thirdSession: SessionRow = {
  id: 's3',
  createdAt: new Date(NOW - 50 * HOUR).toISOString(),
  lastUsedAt: new Date(NOW - 8 * HOUR).toISOString(),
  expiresAt: new Date(NOW + 10 * HOUR).toISOString(),
  current: false,
}

function renderView(overrides: Partial<ActiveSessionsViewProps> = {}): ActiveSessionsViewProps {
  const props: ActiveSessionsViewProps = {
    status: SessionsStatus.Ready,
    sessions: [currentSession, otherSession],
    endingId: null,
    endingOthers: false,
    actionError: null,
    onEnd: vi.fn(),
    onEndOthers: vi.fn(),
    onRetry: vi.fn(),
    ...overrides,
  }
  renderWithProviders(<ActiveSessionsView {...props} />)
  return props
}

beforeAll(async () => {
  i18n.addResourceBundle('pl', 'translation', sessionsResources.pl, true, true)
  i18n.addResourceBundle('en', 'translation', sessionsResources.en, true, true)
  await i18n.changeLanguage('pl')
})

beforeEach(() => {
  installViewport(DESKTOP_WIDTH)
})

afterEach(async () => {
  cleanup()
  installViewport(DESKTOP_WIDTH)
  await i18n.changeLanguage('pl')
})

describe('active sessions view', () => {
  it('the session list marks the current session and offers no logout for it', () => {
    renderView()

    const badge = screen.getByText('to urządzenie')
    const currentRow = badge.closest('tr')
    if (currentRow === null) {
      throw new Error('No table row for the current session')
    }

    expect(within(currentRow).queryByRole('button', { name: 'Wyloguj' })).toBeNull()
    const logout = screen.getByRole('button', { name: 'Wyloguj' })
    expect(logout.closest('tr')).not.toBe(currentRow)
  })

  it('logging out one session reports its id', () => {
    const props = renderView()

    const logout = screen.getByRole('button', { name: 'Wyloguj' })
    fireEvent.click(logout)

    expect(props.onEnd).toHaveBeenCalledWith('s2')
    expect(props.onEnd).toHaveBeenCalledTimes(1)
  })

  it('logging out other devices asks for confirmation with their count', async () => {
    const props = renderView({ sessions: [currentSession, otherSession, thirdSession] })

    fireEvent.click(screen.getByRole('button', { name: 'Wyloguj inne urządzenia' }))
    const dialog = await screen.findByRole('dialog')

    expect(props.onEndOthers).not.toHaveBeenCalled()
    expect(within(dialog).getByText(/Zakończysz 2 sesje/)).toBeDefined()
    expect(within(dialog).getByText(/Bieżąca sesja zostaje aktywna/)).toBeDefined()
    expect(within(dialog).getByText(/Tokeny API nie zostaną unieważnione/)).toBeDefined()

    fireEvent.click(within(dialog).getByRole('button', { name: 'Wyloguj inne urządzenia' }))
    expect(props.onEndOthers).toHaveBeenCalledTimes(1)
  })

  it('logging out other devices is disabled when there are none', () => {
    const props = renderView({ sessions: [currentSession] })

    const button = screen.getByRole('button', { name: 'Wyloguj inne urządzenia' })

    expect((button as HTMLButtonElement).disabled).toBe(true)
    expect(props.onEndOthers).not.toHaveBeenCalled()
  })
})

describe('active sessions states', () => {
  it('the session list offers a retry after an error', () => {
    const props = renderView({ status: SessionsStatus.Error, sessions: [] })

    fireEvent.click(screen.getByRole('button', { name: 'Spróbuj ponownie' }))

    expect(props.onRetry).toHaveBeenCalledTimes(1)
  })

  it('the session list shows a skeleton while loading', () => {
    renderView({ status: SessionsStatus.Loading, sessions: [] })

    expect(screen.getByRole('status', { name: 'Ładowanie sesji…' })).toBeDefined()
  })

  it('on mobile the sessions are cards with touch targets of 44 px', () => {
    installViewport(MOBILE_WIDTH)
    renderView()

    expect(screen.queryByRole('table')).toBeNull()
    const cards = screen.getAllByRole('article')
    expect(cards).toHaveLength(2)
    const firstCard = cards[0]
    if (firstCard === undefined) {
      throw new Error('No session card rendered')
    }

    const touchToken = coreTokens.shared['--app-size-control-touch'] ?? ''
    const touchPixels = Number.parseFloat(touchToken) * PIXELS_PER_REM
    expect(touchPixels).toBe(44)
    expect(firstCard.style.minHeight).toBe('var(--app-size-control-touch)')

    const logout = screen.getByRole('button', { name: 'Wyloguj' })
    expect(logout.style.minHeight).toBe('var(--app-size-control-touch)')
  })
})
