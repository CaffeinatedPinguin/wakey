import { expect, it } from 'vitest'
import { formatSeconds } from './format'

it('formats a duration in seconds with the locale unit', () => {
  expect(formatSeconds(60, 'pl')).toBe('60 s')
})
