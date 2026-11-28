import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, it } from 'vitest'
import i18n from '../app/i18n'
import { ErrorCode } from '../shared/api/generated/enums'
import type { ChecksApiMock } from './checksApiMock'
import { createChecksApiMock, makeCheck } from './checksApiMock'
import { installMockApi } from './mockApi'
import { renderApp } from './renderApp'
import { installViewport } from './viewport'

const DESKTOP_WIDTH = 1024

let api: ChecksApiMock

beforeEach(() => {
  api = createChecksApiMock()
  api.state.checks = [makeCheck({ id: 'c1' })]
  installMockApi(api.handler)
  installViewport(DESKTOP_WIDTH)
})

afterEach(async () => {
  cleanup()
  installViewport(DESKTOP_WIDTH)
  await i18n.changeLanguage('pl')
})

it('a 401 from a check action leads to the login screen', async () => {
  // given a row action the server rejects with an expired session
  api.state.failPause = {
    status: 401,
    data: { code: ErrorCode.UNAUTHENTICATED },
  }
  renderApp('/checks?space=alpha')
  await screen.findByText('API płatności')

  // when the row action runs
  fireEvent.click(screen.getByRole('button', { name: 'Akcje checka API płatności' }))
  fireEvent.click(await screen.findByRole('menuitem', { name: 'Pauza' }))

  // then the mutation cache sends the user to the login screen
  await waitFor(() => {
    expect(api.state.pauseCalls).toEqual(['c1'])
  })
  expect(await screen.findByRole('link', { name: 'Zaloguj się' })).toBeTruthy()
})
