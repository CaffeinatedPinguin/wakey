import { Alert, Button, Skeleton, Stack, Text } from '@mantine/core'
import { IconAlertTriangle, IconInbox, IconRefresh } from '@tabler/icons-react'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { touchStyle } from '../../../shared/theme/mantine/styles'
import { TokensText } from '../translations'

const SKELETON_ROWS = ['first', 'second', 'third']

export function TokensLoading(): ReactElement {
  const { t } = useTranslation()

  return (
    <Stack gap="sm" role="status" aria-label={t(TokensText.list.loading)}>
      <Text size="sm" c="dimmed">
        {t(TokensText.list.loading)}
      </Text>
      {SKELETON_ROWS.map((row) => (
        <Skeleton key={row} height="var(--app-size-row)" />
      ))}
    </Stack>
  )
}

export function TokensError({ onRetry }: { onRetry: () => void }): ReactElement {
  const { t } = useTranslation()

  return (
    <Alert
      color="danger"
      title={t(TokensText.list.error)}
      icon={<IconAlertTriangle size="var(--app-size-icon)" />}
    >
      <Button
        variant="light"
        style={touchStyle}
        leftSection={<IconRefresh size="var(--app-size-icon)" />}
        onClick={onRetry}
      >
        {t('common.retry')}
      </Button>
    </Alert>
  )
}

export function TokensEmpty(): ReactElement {
  const { t } = useTranslation()

  return (
    <Stack align="center" gap="sm" py="xl">
      <IconInbox size="var(--app-size-control-large)" aria-hidden />
      <Text c="dimmed" ta="center">
        {t(TokensText.list.empty)}
      </Text>
    </Stack>
  )
}
