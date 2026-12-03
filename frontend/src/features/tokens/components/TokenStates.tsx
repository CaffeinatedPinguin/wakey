import { Alert, Button, Skeleton, Stack, Text, Title } from '@mantine/core'
import { IconAlertTriangle, IconInbox, IconRefresh } from '@tabler/icons-react'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { touchStyle } from '../../../shared/theme/mantine/styles'

const SKELETON_ROWS = ['first', 'second', 'third']

export function TokensLoading(): ReactElement {
  const { t } = useTranslation()

  return (
    <Stack gap="sm" role="status" aria-label={t('tokens.list.loading')}>
      <Text size="sm" c="dimmed">
        {t('tokens.list.loading')}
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
      title={t('tokens.list.error')}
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
        {t('tokens.list.empty')}
      </Text>
    </Stack>
  )
}

export function TokensMissingSpace(): ReactElement {
  const { t } = useTranslation()

  return (
    <Stack gap="md">
      <Title order={2}>{t('tokens.title')}</Title>
      <Stack align="center" gap="sm" py="xl">
        <IconInbox size="var(--app-size-control-large)" aria-hidden />
        <Text c="dimmed" ta="center">
          {t('tokens.list.missingSpace')}
        </Text>
      </Stack>
    </Stack>
  )
}
