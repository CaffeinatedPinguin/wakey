import { Alert, Button, Code, CopyButton, Group, Stack, Text } from '@mantine/core'
import { IconCopy, IconKey } from '@tabler/icons-react'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { touchStyle } from '../../../shared/theme/mantine/styles'
import { TokensText } from '../translations'
import type { CreatedTokenSecret } from '../types'

interface SecretPanelProps {
  createdSecret: CreatedTokenSecret
  onDismiss: () => void
}

export function SecretPanel({ createdSecret, onDismiss }: SecretPanelProps): ReactElement {
  const { t } = useTranslation()

  return (
    <Alert
      color="degraded"
      title={t(TokensText.secret.title, { name: createdSecret.name })}
      icon={<IconKey size="var(--app-size-icon)" />}
    >
      <Stack gap="sm">
        <Text size="sm">{t(TokensText.secret.warning)}</Text>
        <Code block>{createdSecret.secret}</Code>
        <Group gap="sm">
          <CopyButton value={createdSecret.secret}>
            {({ copied, copy }) => (
              <Button
                variant="default"
                style={touchStyle}
                leftSection={<IconCopy size="var(--app-size-icon)" />}
                onClick={copy}
              >
                {copied ? t(TokensText.secret.copied) : t(TokensText.secret.copy)}
              </Button>
            )}
          </CopyButton>
          <Button variant="default" style={touchStyle} onClick={onDismiss}>
            {t('common.close')}
          </Button>
        </Group>
      </Stack>
    </Alert>
  )
}
