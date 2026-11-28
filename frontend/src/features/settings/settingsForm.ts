import type { TFunction } from 'i18next'
import { ClientErrorCode, toApiException } from '../../shared/api/apiException'
import { applyApiException } from '../../shared/api/formErrors'
import type { ApiExceptionForm } from '../../shared/api/formErrors'
import { ErrorCode } from '../../shared/api/generated/enums'
import type { SpaceSetting } from './api/settings.schemas'
import type { SettingRowData } from './types'

export type SettingsFormValues = Record<string, string>

// Mantine form paths split on dots, while a setting key may contain them
// (`check.interval`). Encoding keeps the key-to-path mapping injective.
export function settingPath(key: string): string {
  return encodeURIComponent(key).replaceAll('.', '%2E')
}

function valuesOf(entries: Readonly<Record<string, string>>): SettingsFormValues {
  return Object.fromEntries(
    Object.entries(entries).map(([key, value]) => [settingPath(key), value]),
  )
}

export function settingsValues(settings: readonly SpaceSetting[]): SettingsFormValues {
  return valuesOf(Object.fromEntries(settings.map((setting) => [setting.key, setting.value])))
}

export function rowsValues(rows: readonly SettingRowData[]): SettingsFormValues {
  return valuesOf(Object.fromEntries(rows.map((row) => [row.key, row.value])))
}

function formatBound(bound: unknown, unit: string | undefined): string {
  if (typeof bound === 'number') {
    return unit === undefined ? String(bound) : `${String(bound)} ${unit}`
  }
  if (typeof bound === 'string') {
    return unit !== undefined && /^\d+$/.test(bound) ? `${bound} ${unit}` : bound
  }
  return ''
}

// Field errors go through the shared API-to-form mapping; only the plan bound
// needs the setting unit, and a rejected value is not the generic invalid-value
// message.
export function settingErrorMessage(
  form: ApiExceptionForm,
  error: unknown,
  t: TFunction,
  unit: string | undefined,
): string | null {
  const message = applyApiException(form, error, t)
  if (message === null) {
    return null
  }
  const exception = toApiException(error)
  if (exception.code === ErrorCode.OUT_OF_PLAN) {
    return t('settings.fieldError.outOfPlan', { bound: formatBound(exception.params.bound, unit) })
  }
  if (exception.code === ErrorCode.VALIDATION_FAILED) {
    return t('settings.fieldError.generic')
  }
  if (isRetryableSettingError(error)) {
    return t('settings.fieldError.saveFailed')
  }
  return message
}

export function isRetryableSettingError(error: unknown): boolean {
  const code = toApiException(error).code
  return (
    code === ErrorCode.INTERNAL_ERROR ||
    code === ClientErrorCode.NETWORK ||
    code === ClientErrorCode.UNKNOWN
  )
}
