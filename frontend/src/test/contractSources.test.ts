import { expect, it } from 'vitest'
import i18n from '../app/i18n'
import { ApiException } from '../shared/api/apiException'
import { ErrorCode, Language } from '../shared/api/generated/enums'
import { LIST_CHECKS_QUERY_Q_MAX_LENGTH } from '../shared/api/generated/limits'
import { validateChecksSearch } from '../features/checks/api/checks.search'
import { isRetryableSettingError, settingErrorMessage } from '../features/settings/settingsForm'

it('the settings field errors come from the contract vocabulary', () => {
  // given the form mapping and errors the server can return
  const form = { getValues: () => ({}), setErrors: () => undefined }
  const outOfPlan = new ApiException({ code: ErrorCode.OUT_OF_PLAN, params: { bound: 300 } })
  const validation = new ApiException({ code: ErrorCode.VALIDATION_FAILED })
  const forbidden = new ApiException({ code: ErrorCode.FORBIDDEN })
  const serverFailure = new ApiException({ code: ErrorCode.INTERNAL_ERROR })

  // then the plan bound carries the setting unit
  expect(settingErrorMessage(form, outOfPlan, i18n.t, 's')).toBe('Poza planem: maksymalnie 300 s.')
  // then a rejected value and a forbidden change have distinct messages
  expect(settingErrorMessage(form, validation, i18n.t, undefined)).toBe('Nieprawidłowa wartość.')
  expect(settingErrorMessage(form, forbidden, i18n.t, undefined)).toBe(
    'Brak uprawnień do tej operacji.',
  )

  // then only a transient server failure can be retried by the next blur
  expect(isRetryableSettingError(serverFailure)).toBe(true)
  expect(isRetryableSettingError(validation)).toBe(false)
})

it('the app languages come from the contract', () => {
  // given the languages generated from the contract
  const languages = Object.values(Language)

  // then the default language is a contract value
  expect(i18n.language).toBe(Language.PL)

  // and the fallback is the contract fallback
  const fallbacks = Array.isArray(i18n.options.fallbackLng)
    ? i18n.options.fallbackLng
    : [i18n.options.fallbackLng]
  expect(fallbacks).toContain(Language.EN)

  // and the shipped bundles are exactly the contract languages
  expect(Object.keys(i18n.options.resources ?? {}).sort()).toEqual([...languages].sort())
})

it('the check search caps the text query at the contract limit', () => {
  // given a query above the contract limit and one exactly at it
  const overLimit = 'a'.repeat(LIST_CHECKS_QUERY_Q_MAX_LENGTH + 20)
  const atLimit = 'a'.repeat(LIST_CHECKS_QUERY_Q_MAX_LENGTH)

  // when the search params are validated
  const capped = validateChecksSearch({ q: overLimit })
  const unchanged = validateChecksSearch({ q: atLimit })

  // then the query is cut to the contract limit and a shorter one is untouched
  expect(capped.q).toBe(overLimit.slice(0, LIST_CHECKS_QUERY_Q_MAX_LENGTH))
  expect(capped.q).toHaveLength(LIST_CHECKS_QUERY_Q_MAX_LENGTH)
  expect(unchanged.q).toBe(atLimit)
})
