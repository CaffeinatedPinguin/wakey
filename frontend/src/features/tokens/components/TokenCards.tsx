import { Card, Group, Stack, Text } from '@mantine/core'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { scopeLabel, tokenDate } from '../display'
import { tokenState } from '../model'
import { TokensText } from '../translations'
import type { TokenRow } from '../types'
import { TokenRevokeAction } from './TokenRevokeAction'
import { TokenStateBadge } from './TokenStateBadge'

interface TokenCardProps {
  token: TokenRow
  now: Date
  revokingId: string | null
  onRevoke: (id: string) => void
}

interface TokenCardsProps {
  tokens: TokenRow[]
  now: Date
  revokingId: string | null
  onRevoke: (id: string) => void
}

function TokenCard({ token, now, revokingId, onRevoke }: TokenCardProps): ReactElement {
  const { t, i18n } = useTranslation()
  const locale = i18n.language
  const expiry = tokenDate(token.expiresAt, TokensText.expiryNever, now, locale, t)
  const lastUsed = tokenDate(token.lastUsedAt, TokensText.lastUsedNever, now, locale, t)

  return (
    <Card component="article" aria-label={token.name} withBorder padding="sm">
      <Stack gap="xs">
        <Group justify="space-between" align="flex-start" gap="sm">
          <Text fw={600}>{token.name}</Text>
          <TokenStateBadge state={tokenState(token, now)} />
        </Group>
        <Text size="sm">{scopeLabel(token.scope, t)}</Text>
        <Text size="sm">
          {t(TokensText.columns.expiry)}: {expiry}
        </Text>
        <Text size="sm">
          {t(TokensText.columns.lastUsed)}: {lastUsed}
        </Text>
        <TokenRevokeAction token={token} now={now} revokingId={revokingId} onRevoke={onRevoke} />
      </Stack>
    </Card>
  )
}

export function TokenCards({ tokens, now, revokingId, onRevoke }: TokenCardsProps): ReactElement {
  return (
    <Stack gap="sm">
      {tokens.map((token) => (
        <TokenCard
          key={token.id}
          token={token}
          now={now}
          revokingId={revokingId}
          onRevoke={onRevoke}
        />
      ))}
    </Stack>
  )
}
