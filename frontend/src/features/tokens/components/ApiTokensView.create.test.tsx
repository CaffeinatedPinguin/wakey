import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import type { RenderResult } from '@testing-library/react'
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest'
import { AppThemeProvider } from '../../../app/App'
import i18n from '../../../app/i18n'
import {
  NOW,
  installTokensTranslations,
  renderTokensView,
  tokenRow,
  tokensViewProps,
} from '../../../test/tokens'
import { installViewport } from '../../../test/viewport'
import { TokenScope } from '../types'
import { ApiTokensView } from './ApiTokensView'

const DESKTOP_WIDTH = 1024
const EXPIRY_DATE = '2026-12-10'
const EXPIRY_ISO = '2026-12-10T23:59:59.999Z'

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

async function openForm(): Promise<HTMLElement> {
  fireEvent.click(screen.getByRole('button', { name: 'Nowy token' }))
  return screen.findByRole('dialog')
}

function fillName(dialog: HTMLElement, name: string): void {
  fireEvent.change(within(dialog).getByLabelText('Nazwa'), { target: { value: name } })
}

describe('token creation form', () => {
  it('creating a token reports the trimmed name, scope and expiry', async () => {
    const { props } = renderTokensView()
    const dialog = await openForm()

    fillName(dialog, '  ci deploy  ')
    fireEvent.click(within(dialog).getByDisplayValue(TokenScope.WRITE))
    fireEvent.change(within(dialog).getByLabelText('Data ważności'), {
      target: { value: EXPIRY_DATE },
    })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Utwórz' }))

    expect(props.actions.onCreate).toHaveBeenCalledWith({
      name: 'ci deploy',
      scope: TokenScope.WRITE,
      expiresAt: EXPIRY_ISO,
    })
  })

  it('a viewer can create only a read token', async () => {
    const { props } = renderTokensView({ canWrite: false })
    const dialog = await openForm()

    expect(within(dialog).queryByDisplayValue(TokenScope.WRITE)).toBeNull()
    fillName(dialog, 'viewer-token')
    fireEvent.click(within(dialog).getByRole('button', { name: 'Utwórz' }))

    expect(props.actions.onCreate).toHaveBeenCalledWith({
      name: 'viewer-token',
      scope: TokenScope.READ,
      expiresAt: null,
    })
  })

  it('a past expiry date is rejected without calling onCreate', async () => {
    const { props } = renderTokensView()
    const dialog = await openForm()

    fillName(dialog, 'late-token')
    fireEvent.change(within(dialog).getByLabelText('Data ważności'), {
      target: { value: '2026-11-01' },
    })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Utwórz' }))

    expect(props.actions.onCreate).not.toHaveBeenCalled()
    expect(within(dialog).getByText('Data ważności musi być w przyszłości.')).toBeDefined()
  })
})

describe('new token secret', () => {
  it('the new secret is shown once with a copy button and can be dismissed', () => {
    const secret = 'wk_live_7f3a9c2e4b6d8f0a'
    const props = tokensViewProps({
      tokens: [tokenRow()],
      createdSecret: { name: 'ci-deploy-2', secret },
    })
    const view: RenderResult = render(
      <AppThemeProvider env="test">
        <ApiTokensView {...props} />
      </AppThemeProvider>,
    )

    expect(screen.getByText(/ci-deploy-2/)).toBeDefined()
    expect(screen.getByText('Skopiuj go teraz. Nie pokażemy go ponownie.')).toBeDefined()
    expect(screen.getByText(secret)).toBeDefined()
    expect(screen.getByRole('button', { name: 'Kopiuj' })).toBeDefined()

    fireEvent.click(screen.getByRole('button', { name: 'Zamknij' }))
    expect(props.actions.onDismissSecret).toHaveBeenCalledTimes(1)

    view.rerender(
      <AppThemeProvider env="test">
        <ApiTokensView {...props} createdSecret={null} />
      </AppThemeProvider>,
    )
    expect(screen.queryByText(secret)).toBeNull()
  })
})
