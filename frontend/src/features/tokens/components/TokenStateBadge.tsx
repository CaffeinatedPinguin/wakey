import { Badge } from '@mantine/core'
import { IconBan, IconCircleCheck, IconClock } from '@tabler/icons-react'
import type { ComponentType, ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { TokenState } from '../model'
import { TokensText } from '../translations'

interface TokenStateBadgeProps {
  state: TokenState
}

type IconComponent = ComponentType<{ size?: string | number }>

const STATE_COLORS: Record<TokenState, string> = {
  [TokenState.ACTIVE]: 'up',
  [TokenState.EXPIRED]: 'degraded',
  [TokenState.REVOKED]: 'down',
}

const STATE_ICONS: Record<TokenState, IconComponent> = {
  [TokenState.ACTIVE]: IconCircleCheck,
  [TokenState.EXPIRED]: IconClock,
  [TokenState.REVOKED]: IconBan,
}

export function TokenStateBadge({ state }: TokenStateBadgeProps): ReactElement {
  const { t } = useTranslation()
  const Icon = STATE_ICONS[state]

  return (
    <Badge color={STATE_COLORS[state]} leftSection={<Icon size="var(--app-size-icon-sm)" />}>
      {t(TokensText.state[state])}
    </Badge>
  )
}
