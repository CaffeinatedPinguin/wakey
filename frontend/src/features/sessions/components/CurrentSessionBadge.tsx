import { Badge, Group } from '@mantine/core'
import { IconDeviceDesktop } from '@tabler/icons-react'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'

export function CurrentSessionBadge(): ReactElement {
  const { t } = useTranslation()

  return (
    <Badge color="brand" variant="light" size="sm" tt="none">
      <Group gap="xs" wrap="nowrap">
        <IconDeviceDesktop size="var(--app-size-icon)" aria-hidden />
        <span>{t('sessions.current')}</span>
      </Group>
    </Badge>
  )
}
