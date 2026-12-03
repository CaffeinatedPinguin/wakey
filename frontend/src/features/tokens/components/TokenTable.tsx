import { Table } from '@mantine/core'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { scopeLabel, tokenDate } from '../display'
import { tokenState } from '../model'
import { TokensText } from '../translations'
import type { TokenRow } from '../types'
import { TokenRevokeAction } from './TokenRevokeAction'
import { TokenStateBadge } from './TokenStateBadge'

interface TokenTableProps {
  tokens: TokenRow[]
  now: Date
  revokingId: string | null
  onRevoke: (id: string) => void
}

export function TokenTable({ tokens, now, revokingId, onRevoke }: TokenTableProps): ReactElement {
  const { t, i18n } = useTranslation()
  const locale = i18n.language

  return (
    <Table>
      <Table.Thead>
        <Table.Tr>
          <Table.Th>{t(TokensText.columns.name)}</Table.Th>
          <Table.Th>{t(TokensText.columns.scope)}</Table.Th>
          <Table.Th>{t(TokensText.columns.expiry)}</Table.Th>
          <Table.Th>{t(TokensText.columns.lastUsed)}</Table.Th>
          <Table.Th>{t(TokensText.columns.state)}</Table.Th>
          <Table.Th>{t(TokensText.columns.actions)}</Table.Th>
        </Table.Tr>
      </Table.Thead>
      <Table.Tbody>
        {tokens.map((token) => {
          const expiry = tokenDate(token.expiresAt, TokensText.expiryNever, now, locale, t)
          const lastUsed = tokenDate(token.lastUsedAt, TokensText.lastUsedNever, now, locale, t)
          return (
            <Table.Tr key={token.id}>
              <Table.Td>{token.name}</Table.Td>
              <Table.Td>{scopeLabel(token.scope, t)}</Table.Td>
              <Table.Td>{expiry}</Table.Td>
              <Table.Td>{lastUsed}</Table.Td>
              <Table.Td>
                <TokenStateBadge state={tokenState(token, now)} />
              </Table.Td>
              <Table.Td>
                <TokenRevokeAction
                  token={token}
                  now={now}
                  revokingId={revokingId}
                  onRevoke={onRevoke}
                />
              </Table.Td>
            </Table.Tr>
          )
        })}
      </Table.Tbody>
    </Table>
  )
}
