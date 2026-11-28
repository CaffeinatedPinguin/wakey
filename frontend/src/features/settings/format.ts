import { formatSeconds } from '../../shared/ui'
import type { SettingRowData } from './types'

const SECOND_UNIT = 's'

export function displayValue(row: SettingRowData, locale: string): string {
  if (row.unit === SECOND_UNIT) {
    const seconds = Number(row.value)
    if (!Number.isNaN(seconds)) {
      return formatSeconds(seconds, locale)
    }
  }
  return row.unit === undefined ? row.value : `${row.value} ${row.unit}`
}
