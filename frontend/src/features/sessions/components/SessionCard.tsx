import { Group, Paper, Stack, Text } from '@mantine/core'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { formatRelativeAge } from '../../../shared/ui'
import type { SessionRow } from '../types'
import { CurrentSessionBadge } from './CurrentSessionBadge'
import { SessionLogoutButton } from './SessionLogoutButton'
import { cardStyle } from './sessionsStyles'

interface SessionCardProps {
  row: SessionRow
  endingId: string | null
  onEnd: (id: string) => void
}

function Fact({ label, value }: { label: string; value: string }): ReactElement {
  return (
    <Group justify="space-between" gap="sm" wrap="nowrap">
      <Text size="sm" c="dimmed">
        {label}
      </Text>
      <Text size="sm">{value}</Text>
    </Group>
  )
}

export function SessionCard({ row, endingId, onEnd }: SessionCardProps): ReactElement {
  const { t, i18n } = useTranslation()
  const now = new Date()

  return (
    <Paper withBorder role="article" style={cardStyle}>
      <Stack gap="xs">
        <Fact
          label={t('sessions.columns.createdAt')}
          value={formatRelativeAge(row.createdAt, now, i18n.language)}
        />
        <Fact
          label={t('sessions.columns.lastUsedAt')}
          value={formatRelativeAge(row.lastUsedAt, now, i18n.language)}
        />
        <Fact
          label={t('sessions.columns.expiresAt')}
          value={formatRelativeAge(row.expiresAt, now, i18n.language)}
        />
        <Group justify="flex-end">
          {row.current ? (
            <CurrentSessionBadge />
          ) : (
            <SessionLogoutButton id={row.id} loading={endingId === row.id} onEnd={onEnd} />
          )}
        </Group>
      </Stack>
    </Paper>
  )
}
