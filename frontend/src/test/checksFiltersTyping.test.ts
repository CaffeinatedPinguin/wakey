import { expect, it } from 'vitest'
import { CheckState, CheckType } from '../shared/api/generated/enums'
import { validateChecksSearch } from '../features/checks/api/checks.search'

it('the search keeps one contract value and reads the first value of an old array', () => {
  // given a URL that carries contract values next to unknown ones
  const search = validateChecksSearch({ state: 'DOWN', type: 'HTTP' })
  const unknown = validateChecksSearch({ state: 'MISSING', type: 'MISSING' })

  // when a previous version of the page left an array in the URL
  const legacy = validateChecksSearch({ state: ['DOWN', 'UP'], type: ['HTTP'] })
  const blank = validateChecksSearch({ q: '   ', state: 'down' })

  // then one contract value stays and invalid or blank values are dropped
  expect(search).toEqual({ state: CheckState.DOWN, type: CheckType.HTTP })
  expect(unknown).toEqual({})
  expect(legacy).toEqual({ state: CheckState.DOWN, type: CheckType.HTTP })
  expect(blank).toEqual({})
})
