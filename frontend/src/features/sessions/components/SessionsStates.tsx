import { Alert, Button, Skeleton, Stack, Text } from '@mantine/core'
import { IconAlertTriangle, IconRefresh } from '@tabler/icons-react'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { touchStyle } from '../../../shared/theme/mantine/styles'

export function SessionsLoading(): ReactElement {
  const { t } = useTranslation()

  return (
    <Stack gap="sm" role="status" aria-label={t('sessions.loading')}>
      <Skeleton height="var(--app-size-row)" />
      <Skeleton height="var(--app-size-row)" />
      <Skeleton height="var(--app-size-row)" />
    </Stack>
  )
}

export function SessionsError({ onRetry }: { onRetry: () => void }): ReactElement {
  const { t } = useTranslation()

  return (
    <Alert
      color="danger"
      title={t('sessions.error')}
      icon={<IconAlertTriangle size="var(--app-size-icon)" />}
    >
      <Button
        variant="light"
        leftSection={<IconRefresh size="var(--app-size-icon)" />}
        onClick={onRetry}
        style={touchStyle}
      >
        {t('common.retry')}
      </Button>
    </Alert>
  )
}

export function SessionsEmpty(): ReactElement {
  const { t } = useTranslation()

  return (
    <Text c="dimmed" ta="center">
      {t('sessions.empty')}
    </Text>
  )
}
