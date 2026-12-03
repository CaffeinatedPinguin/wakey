import { Alert, Button, Group, Stack, Title } from '@mantine/core'
import { IconPlus } from '@tabler/icons-react'
import type { ReactElement } from 'react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { touchStyle } from '../../../shared/theme/mantine/styles'
import { useIsMobile } from '../../../shared/ui/useIsMobile'
import { nowDate } from '../model'
import { TokensText } from '../translations'
import { TokensStatus } from '../types'
import type { ApiTokensViewInput, TokenRow } from '../types'
import { NewTokenDialog } from './NewTokenDialog'
import { SecretPanel } from './SecretPanel'
import { TokenCards } from './TokenCards'
import { TokensEmpty, TokensError, TokensLoading } from './TokenStates'
import { TokenTable } from './TokenTable'

interface TokensBodyProps {
  status: TokensStatus
  tokens: TokenRow[]
  now: Date
  isMobile: boolean
  revokingId: string | null
  onRevoke: (id: string) => void
  onRetry: () => void
}

function TokensBody(props: TokensBodyProps): ReactElement {
  if (props.status === TokensStatus.LOADING) {
    return <TokensLoading />
  }
  if (props.status === TokensStatus.ERROR) {
    return <TokensError onRetry={props.onRetry} />
  }
  if (props.tokens.length === 0) {
    return <TokensEmpty />
  }
  if (props.isMobile) {
    return (
      <TokenCards
        tokens={props.tokens}
        now={props.now}
        revokingId={props.revokingId}
        onRevoke={props.onRevoke}
      />
    )
  }
  return (
    <TokenTable
      tokens={props.tokens}
      now={props.now}
      revokingId={props.revokingId}
      onRevoke={props.onRevoke}
    />
  )
}

function NewTokenAction({ onClick }: { onClick: () => void }): ReactElement {
  const { t } = useTranslation()

  return (
    <Button
      leftSection={<IconPlus size="var(--app-size-icon)" />}
      style={touchStyle}
      onClick={onClick}
    >
      {t(TokensText.newToken)}
    </Button>
  )
}

export function ApiTokensView(props: ApiTokensViewInput): ReactElement {
  const { t } = useTranslation()
  const isMobile = useIsMobile()
  const [formOpen, setFormOpen] = useState(false)
  const now = nowDate()

  return (
    <Stack gap="md">
      <Group justify="space-between" align="center" gap="sm">
        <Title order={2}>{t(TokensText.title)}</Title>
        {isMobile ? null : (
          <NewTokenAction
            onClick={() => {
              setFormOpen(true)
            }}
          />
        )}
      </Group>
      {props.createdSecret === null ? null : (
        <SecretPanel createdSecret={props.createdSecret} onDismiss={props.onDismissSecret} />
      )}
      {props.createError === null ? null : <Alert color="danger">{props.createError}</Alert>}
      <TokensBody
        status={props.status}
        tokens={props.tokens}
        now={now}
        isMobile={isMobile}
        revokingId={props.revokingId}
        onRevoke={props.onRevoke}
        onRetry={props.onRetry}
      />
      {isMobile ? (
        <NewTokenAction
          onClick={() => {
            setFormOpen(true)
          }}
        />
      ) : null}
      <NewTokenDialog
        opened={formOpen}
        canWrite={props.canWrite}
        creating={props.creating}
        onClose={() => {
          setFormOpen(false)
        }}
        onCreate={props.onCreate}
      />
    </Stack>
  )
}
