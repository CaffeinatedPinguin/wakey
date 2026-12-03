import type { TFunction } from 'i18next'
import type { NewTokenValues, TokenRow, TokenScope } from './types'
import { TokensText } from './translations'

export const TokenState = {
  ACTIVE: 'active',
  EXPIRED: 'expired',
  REVOKED: 'revoked',
} as const
export type TokenState = (typeof TokenState)[keyof typeof TokenState]

export interface TokenFormValues {
  name: string
  scope: TokenScope
  expiryDate: string
}

const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/

// One clock for token validity and relative dates, so a test can freeze it.
export function nowDate(): Date {
  return new Date()
}

export function tokenState(token: TokenRow, now: Date): TokenState {
  if (token.revokedAt !== null) {
    return TokenState.REVOKED
  }
  if (token.expiresAt !== null && new Date(token.expiresAt).getTime() <= now.getTime()) {
    return TokenState.EXPIRED
  }
  return TokenState.ACTIVE
}

// A date input carries a calendar day, so the token lives through its whole UTC day.
export function endOfDayUtc(value: string): string | null {
  if (!DATE_PATTERN.test(value)) {
    return null
  }
  const end = new Date(`${value}T23:59:59.999Z`)
  if (Number.isNaN(end.getTime()) || !end.toISOString().startsWith(value)) {
    return null
  }
  return end.toISOString()
}

export type TokenFormErrors = Partial<Record<keyof TokenFormValues, string>>

export function validateTokenForm(values: TokenFormValues, t: TFunction): TokenFormErrors {
  const errors: TokenFormErrors = {}
  if (values.name.trim() === '') {
    errors.name = t(TokensText.form.nameRequired)
  }
  if (values.expiryDate !== '') {
    const end = endOfDayUtc(values.expiryDate)
    if (end === null) {
      errors.expiryDate = t(TokensText.form.expiryInvalid)
    } else if (new Date(end).getTime() < nowDate().getTime()) {
      errors.expiryDate = t(TokensText.form.expiryPast)
    }
  }
  return errors
}

export function toNewTokenValues(values: TokenFormValues): NewTokenValues | null {
  const expiresAt = values.expiryDate === '' ? null : endOfDayUtc(values.expiryDate)
  if (values.expiryDate !== '' && expiresAt === null) {
    return null
  }
  return { name: values.name.trim(), scope: values.scope, expiresAt }
}
