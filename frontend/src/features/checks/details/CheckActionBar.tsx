import { Button, Group, Menu, Stack, Text } from '@mantine/core'
import { modals } from '@mantine/modals'
import { IconDots, IconPlayerPause, IconPlayerPlay, IconTrash } from '@tabler/icons-react'
import type { TFunction } from 'i18next'
import type { ComponentType, ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { BulkCheckAction } from '../../../shared/api/generated/enums'
import { useIsMobile } from '../../../shared/ui'
import { touchStyle } from '../../../shared/theme/mantine/styles'

interface CheckActionBarProps {
  readonly paused: boolean
  readonly busy: boolean
  readonly onAction: (action: BulkCheckAction) => void
}

interface ActionListProps {
  readonly paused: boolean
  readonly busy: boolean
  readonly onAction: (action: BulkCheckAction) => void
  readonly onDelete: () => void
}

type IconComponent = ComponentType<{ size?: string | number }>

const ACTION_LABEL_KEYS: Record<BulkCheckAction, string> = {
  [BulkCheckAction.PAUSE]: 'checks.details.actions.pause',
  [BulkCheckAction.RESUME]: 'checks.details.actions.resume',
  [BulkCheckAction.DELETE]: 'checks.details.actions.delete',
}

const ACTION_ICONS: Record<BulkCheckAction, IconComponent> = {
  [BulkCheckAction.PAUSE]: IconPlayerPause,
  [BulkCheckAction.RESUME]: IconPlayerPlay,
  [BulkCheckAction.DELETE]: IconTrash,
}

function resolvePauseAction(paused: boolean): BulkCheckAction {
  return paused ? BulkCheckAction.RESUME : BulkCheckAction.PAUSE
}

function DesktopActions(props: ActionListProps): ReactElement {
  const { t } = useTranslation()
  const pauseAction = resolvePauseAction(props.paused)

  return (
    <Group gap="xs">
      <Button
        variant="default"
        disabled={props.busy}
        onClick={() => {
          props.onAction(pauseAction)
        }}
      >
        {t(ACTION_LABEL_KEYS[pauseAction])}
      </Button>
      <Button variant="default" color="danger" disabled={props.busy} onClick={props.onDelete}>
        {t(ACTION_LABEL_KEYS[BulkCheckAction.DELETE])}
      </Button>
    </Group>
  )
}

interface MobileMenuActionProps {
  readonly action: BulkCheckAction
  readonly busy: boolean
  readonly onAction: (action: BulkCheckAction) => void
}

function MobileMenuAction({ action, busy, onAction }: MobileMenuActionProps): ReactElement {
  const { t } = useTranslation()
  const Icon = ACTION_ICONS[action]

  return (
    <Menu.Item
      leftSection={<Icon size="var(--app-size-icon)" />}
      style={touchStyle}
      disabled={busy}
      onClick={() => {
        onAction(action)
      }}
    >
      {t(ACTION_LABEL_KEYS[action])}
    </Menu.Item>
  )
}

function MobileActions(props: ActionListProps): ReactElement {
  const { t } = useTranslation()
  const pauseAction = resolvePauseAction(props.paused)

  return (
    <Menu position="bottom-end" width="var(--app-size-dropdown-min)">
      <Menu.Target>
        <Button
          variant="default"
          leftSection={<IconDots size="var(--app-size-icon)" />}
          aria-label={t('checks.details.actions.menu')}
          style={touchStyle}
          disabled={props.busy}
        >
          {t('checks.details.actions.menu')}
        </Button>
      </Menu.Target>
      <Menu.Dropdown>
        <MobileMenuAction action={pauseAction} busy={props.busy} onAction={props.onAction} />
        <Menu.Item
          leftSection={<IconTrash size="var(--app-size-icon)" />}
          style={touchStyle}
          disabled={props.busy}
          onClick={props.onDelete}
        >
          {t(ACTION_LABEL_KEYS[BulkCheckAction.DELETE])}
        </Menu.Item>
      </Menu.Dropdown>
    </Menu>
  )
}

function confirmDelete(t: TFunction, onConfirm: () => void): void {
  modals.openConfirmModal({
    title: t('checks.details.delete.title'),
    children: (
      <Stack gap="md">
        <Text size="sm">{t('checks.details.delete.body')}</Text>
      </Stack>
    ),
    labels: {
      confirm: t('checks.details.delete.confirm'),
      cancel: t('common.cancel'),
    },
    confirmProps: { color: 'danger' },
    onConfirm,
  })
}

export function CheckActionBar(props: CheckActionBarProps): ReactElement {
  const { t } = useTranslation()
  const isMobile = useIsMobile()

  function requestDelete(): void {
    confirmDelete(t, () => {
      props.onAction(BulkCheckAction.DELETE)
    })
  }

  const actions = {
    paused: props.paused,
    busy: props.busy,
    onAction: props.onAction,
    onDelete: requestDelete,
  }
  return isMobile ? <MobileActions {...actions} /> : <DesktopActions {...actions} />
}
