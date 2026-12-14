import { Table } from '@mantine/core'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { formatRelativeAge } from '../../../shared/ui'
import type { SessionRow } from '../types'
import { CurrentSessionBadge } from './CurrentSessionBadge'
import { SessionLogoutButton } from './SessionLogoutButton'

interface SessionsTableProps {
  sessions: SessionRow[]
  endingId: string | null
  onEnd: (id: string) => void
}

interface SessionTableRowProps {
  row: SessionRow
  endingId: string | null
  onEnd: (id: string) => void
}

function SessionTableRow({ row, endingId, onEnd }: SessionTableRowProps): ReactElement {
  const { i18n } = useTranslation()
  const now = new Date()

  return (
    <Table.Tr>
      <Table.Td>{formatRelativeAge(row.createdAt, now, i18n.language)}</Table.Td>
      <Table.Td>{formatRelativeAge(row.lastUsedAt, now, i18n.language)}</Table.Td>
      <Table.Td>{formatRelativeAge(row.expiresAt, now, i18n.language)}</Table.Td>
      <Table.Td>{row.current ? <CurrentSessionBadge /> : null}</Table.Td>
      <Table.Td>
        {row.current ? null : (
          <SessionLogoutButton id={row.id} loading={endingId === row.id} onEnd={onEnd} />
        )}
      </Table.Td>
    </Table.Tr>
  )
}

function SessionsTableHead(): ReactElement {
  const { t } = useTranslation()

  return (
    <Table.Thead>
      <Table.Tr>
        <Table.Th>{t('sessions.columns.createdAt')}</Table.Th>
        <Table.Th>{t('sessions.columns.lastUsedAt')}</Table.Th>
        <Table.Th>{t('sessions.columns.expiresAt')}</Table.Th>
        <Table.Th>{t('sessions.columns.current')}</Table.Th>
        <Table.Th>{t('sessions.columns.action')}</Table.Th>
      </Table.Tr>
    </Table.Thead>
  )
}

export function SessionsTable({ sessions, endingId, onEnd }: SessionsTableProps): ReactElement {
  return (
    <Table>
      <SessionsTableHead />
      <Table.Tbody>
        {sessions.map((row) => (
          <SessionTableRow key={row.id} row={row} endingId={endingId} onEnd={onEnd} />
        ))}
      </Table.Tbody>
    </Table>
  )
}
