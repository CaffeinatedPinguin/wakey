const MILLIS_PER_MINUTE = 60_000
const MINUTES_PER_HOUR = 60
const HOURS_PER_DAY = 24
const SECOND_UNIT: Intl.NumberFormatOptions['unit'] = 'second'

/** A duration in seconds with the locale's unit formatting, e.g. "60 s". */
export function formatSeconds(seconds: number, locale: string): string {
  return new Intl.NumberFormat(locale, {
    style: 'unit',
    unit: SECOND_UNIT,
    unitDisplay: 'narrow',
  }).format(seconds)
}

/** Relative age of a past timestamp, e.g. "5 minut temu" / "5 minutes ago". */
export function formatRelativeAge(at: string, now: Date, locale: string): string {
  const formatter = new Intl.RelativeTimeFormat(locale, { numeric: 'auto' })
  const minutes = Math.round((now.getTime() - new Date(at).getTime()) / MILLIS_PER_MINUTE)
  if (Math.abs(minutes) < MINUTES_PER_HOUR) {
    return formatter.format(-minutes, 'minute')
  }
  const hours = Math.round(minutes / MINUTES_PER_HOUR)
  if (Math.abs(hours) < HOURS_PER_DAY) {
    return formatter.format(-hours, 'hour')
  }
  return formatter.format(-Math.round(hours / HOURS_PER_DAY), 'day')
}
