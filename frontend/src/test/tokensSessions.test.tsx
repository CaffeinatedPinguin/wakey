import { act, cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import i18n from '../app/i18n'
import { installViewport } from './viewport'
import { renderApp } from './renderApp'
import { installTokenSessionsApi, OTHER_SESSION_ID, SECRET, TOKEN_ID } from './tokensSessionsApi'
import type { ApiState } from './tokensSessionsApi'

const DESKTOP_WIDTH = 1024

let api: ApiState = installTokenSessionsApi()

beforeEach(async () => {
  api = installTokenSessionsApi()
  installViewport(DESKTOP_WIDTH)
  await i18n.changeLanguage('pl')
})

afterEach(async () => {
  cleanup()
  installViewport(DESKTOP_WIDTH)
  await i18n.changeLanguage('pl')
})

async function openCreateDialog(): Promise<HTMLElement> {
  fireEvent.click(screen.getByRole('button', { name: 'Nowy token' }))
  return screen.findByRole('dialog')
}

async function createReleaseToken(): Promise<void> {
  const dialog = await openCreateDialog()
  fireEvent.change(within(dialog).getByLabelText('Nazwa'), { target: { value: 'release' } })
  fireEvent.click(within(dialog).getByRole('button', { name: 'Utwórz' }))
  expect(await screen.findByText(SECRET)).toBeDefined()
}

describe('API tokens tab', () => {
  it('the API tokens tab lists the tokens of the current space from the API', async () => {
    renderApp('/settings/tokens?space=alpha')

    expect(await screen.findByText('ci-deploy')).toBeDefined()
    expect(screen.getByText('Odczyt i zapis')).toBeDefined()
    expect(api.tokenFetches.alpha).toBe(1)
  })

  it('creating a token shows the secret once and refreshes the list', async () => {
    renderApp('/settings/tokens?space=alpha')
    await screen.findByText('ci-deploy')

    await createReleaseToken()

    expect(await screen.findByText('release')).toBeDefined()
    await waitFor(() => {
      expect(api.tokenFetches.alpha).toBeGreaterThanOrEqual(2)
    })
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).toBeNull()
    })
  })

  it('a failed token creation keeps the typed values and shows the error', async () => {
    api.createFails = true
    renderApp('/settings/tokens?space=alpha')
    await screen.findByText('ci-deploy')
    const dialog = await openCreateDialog()

    const name = within(dialog).getByLabelText<HTMLInputElement>('Nazwa')
    fireEvent.change(name, { target: { value: 'broken-token' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Utwórz' }))

    expect(await within(dialog).findByText(/Nazwa musi mieć/)).toBeDefined()
    expect(name.value).toBe('broken-token')
    expect(screen.getByRole('dialog')).toBeDefined()
    expect(screen.queryByText(SECRET)).toBeNull()
  })

  it('switching the space drops the shown secret', async () => {
    const { router } = renderApp('/settings/tokens?space=alpha')
    await screen.findByText('ci-deploy')
    await createReleaseToken()

    await act(async () => {
      await router.navigate({ to: '/settings/tokens', search: { space: 'beta' } })
    })

    await waitFor(() => {
      expect(screen.queryByText(SECRET)).toBeNull()
    })
    expect(await screen.findByText('beta-token')).toBeDefined()
  })

  it('revoking a token calls the API and refreshes the list', async () => {
    renderApp('/settings/tokens?space=alpha')
    await screen.findByText('ci-deploy')

    fireEvent.click(screen.getByRole('button', { name: 'Unieważnij' }))
    const dialog = await screen.findByRole('dialog')
    fireEvent.click(within(dialog).getByRole('button', { name: 'Unieważnij' }))

    await waitFor(() => {
      expect(api.revokedTokenIds).toEqual([TOKEN_ID])
    })
    await waitFor(() => {
      expect(api.tokenFetches.alpha).toBeGreaterThanOrEqual(2)
    })
    expect(await screen.findByText('Unieważniony')).toBeDefined()
  })
})

describe('API tokens space', () => {
  it('the API tokens tab without a space explains it and offers no new token', async () => {
    api.spaces = []
    renderApp('/settings/tokens')

    expect(
      await screen.findByText('Wybierz przestrzeń, żeby zobaczyć jej tokeny API.'),
    ).toBeDefined()
    expect(screen.queryByRole('button', { name: 'Nowy token' })).toBeNull()
    expect(api.tokenFetches.alpha).toBe(0)
    expect(api.tokenFetches.beta).toBe(0)
  })
})

describe('active sessions tab', () => {
  it('the sessions tab lists the sessions and ends one of them', async () => {
    renderApp('/settings/sessions?space=alpha')
    expect(await screen.findByText('to urządzenie')).toBeDefined()

    fireEvent.click(screen.getByRole('button', { name: 'Wyloguj' }))

    await waitFor(() => {
      expect(api.revokedSessionIds).toEqual([OTHER_SESSION_ID])
    })
    await waitFor(() => {
      expect(api.sessionFetches).toBeGreaterThanOrEqual(2)
    })
    expect(screen.queryByRole('button', { name: 'Wyloguj' })).toBeNull()
  })

  it('logging out other devices calls the API and refreshes', async () => {
    renderApp('/settings/sessions?space=alpha')
    expect(await screen.findByText('to urządzenie')).toBeDefined()

    fireEvent.click(screen.getByRole('button', { name: 'Wyloguj inne urządzenia' }))
    const dialog = await screen.findByRole('dialog')
    fireEvent.click(within(dialog).getByRole('button', { name: 'Wyloguj inne urządzenia' }))

    await waitFor(() => {
      expect(api.otherSessionsRevoked).toBe(true)
    })
    await waitFor(() => {
      expect(api.sessionFetches).toBeGreaterThanOrEqual(2)
    })
    expect(screen.queryByRole('button', { name: 'Wyloguj' })).toBeNull()
  })
})

describe('settings tabs', () => {
  it('the settings tabs keep the space in the URL', async () => {
    const { router } = renderApp('/settings?space=alpha')

    fireEvent.click(await screen.findByRole('link', { name: 'Tokeny API' }))
    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/settings/tokens')
    })
    expect(router.state.location.search).toEqual({ space: 'alpha' })

    fireEvent.click(screen.getByRole('link', { name: 'Aktywne sesje' }))
    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/settings/sessions')
    })
    expect(router.state.location.search).toEqual({ space: 'alpha' })
  })
})
