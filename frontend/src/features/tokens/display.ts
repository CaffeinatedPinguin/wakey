import type { TFunction } from 'i18next'
import { formatRelativeAge } from '../../shared/ui/format'
import type { TokenScope } from './types'

export function scopeLabel(scope: TokenScope, t: TFunction): string {
  return t(`tokens.scope.${scope}`)
}

export function tokenDate(
  at: string | null,
  emptyKey: string,
  now: Date,
  locale: string,
  t: TFunction,
): string {
  return at === null ? t(emptyKey) : formatRelativeAge(at, now, locale)
}
