import { Alert, Button, Group, Stack, Text } from '@mantine/core'
import { modals } from '@mantine/modals'
import { IconLogout } from '@tabler/icons-react'
import type { TFunction } from 'i18next'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { useIsMobile } from '../../../shared/ui'
import { touchStyle } from '../../../shared/theme/mantine/styles'
import { SessionCard } from './SessionCard'
import { SessionsEmpty, SessionsError, SessionsLoading } from './SessionsStates'
import { SessionsTable } from './SessionsTable'
import { SessionsStatus } from '../types'
import type { ActiveSessionsViewProps, SessionRow } from '../types'

function openEndOthersConfirm(t: TFunction, count: number, onConfirm: () => void): void {
  modals.openConfirmModal({
    title: t('sessions.confirmTitle'),
    children: <Text size="sm">{t('sessions.confirmBody', { count })}</Text>,
    labels: { confirm: t('sessions.logoutOthers'), cancel: t('common.cancel') },
    confirmProps: { color: 'danger' },
    onConfirm,
  })
}

interface SessionsToolbarProps {
  total: number
  others: number
  endingOthers: boolean
  onEndOthers: () => void
}

function SessionsToolbar(props: SessionsToolbarProps): ReactElement {
  const { t } = useTranslation()
  const disabled = props.others === 0 || props.endingOthers

  return (
    <Group justify="space-between" align="center" gap="sm" wrap="wrap">
      <Text size="sm" c="dimmed">
        {t('sessions.summary', { count: props.total })}
      </Text>
      <Button
        variant="light"
        color="danger"
        leftSection={<IconLogout size="var(--app-size-icon)" />}
        disabled={disabled}
        loading={props.endingOthers}
        style={touchStyle}
        onClick={() => {
          openEndOthersConfirm(t, props.others, props.onEndOthers)
        }}
      >
        {t('sessions.logoutOthers')}
      </Button>
    </Group>
  )
}

interface SessionsListProps {
  sessions: SessionRow[]
  endingId: string | null
  isMobile: boolean
  onEnd: (id: string) => void
}

function SessionsList({ sessions, endingId, isMobile, onEnd }: SessionsListProps): ReactElement {
  if (!isMobile) {
    return <SessionsTable sessions={sessions} endingId={endingId} onEnd={onEnd} />
  }

  return (
    <Stack gap="sm">
      {sessions.map((row) => (
        <SessionCard key={row.id} row={row} endingId={endingId} onEnd={onEnd} />
      ))}
    </Stack>
  )
}

export function ActiveSessionsView(props: ActiveSessionsViewProps): ReactElement {
  const isMobile = useIsMobile()

  if (props.status === SessionsStatus.Loading) {
    return <SessionsLoading />
  }
  if (props.status === SessionsStatus.Error) {
    return <SessionsError onRetry={props.onRetry} />
  }
  if (props.sessions.length === 0) {
    return <SessionsEmpty />
  }

  const others = props.sessions.filter((session) => !session.current).length

  return (
    <Stack gap="md">
      <SessionsToolbar
        total={props.sessions.length}
        others={others}
        endingOthers={props.endingOthers}
        onEndOthers={props.onEndOthers}
      />
      {props.actionError === null ? null : <Alert color="danger">{props.actionError}</Alert>}
      <SessionsList
        sessions={props.sessions}
        endingId={props.endingId}
        isMobile={isMobile}
        onEnd={props.onEnd}
      />
    </Stack>
  )
}
