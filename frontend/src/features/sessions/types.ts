export const SessionsStatus = {
  Loading: 'loading',
  Ready: 'ready',
  Error: 'error',
} as const

export type SessionsStatus = (typeof SessionsStatus)[keyof typeof SessionsStatus]

export interface SessionRow {
  id: string
  createdAt: string
  lastUsedAt: string
  expiresAt: string
  current: boolean
}

export interface ActiveSessionsViewProps {
  status: SessionsStatus
  sessions: SessionRow[]
  endingId: string | null
  endingOthers: boolean
  actionError: string | null
  onEnd: (id: string) => void
  onEndOthers: () => void
  onRetry: () => void
}
