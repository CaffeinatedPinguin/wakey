import { Button, Group, Stack, Text, Title } from '@mantine/core'
import { useForm } from '@mantine/form'
import type { UseFormReturnType } from '@mantine/form'
import { modals } from '@mantine/modals'
import { IconArrowBackUp } from '@tabler/icons-react'
import type { TFunction } from 'i18next'
import type { ReactElement } from 'react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { SettingSource } from '../../shared/api/generated/enums'
import { PageFrame } from '../../shared/ui/PageFrame'
import { useIsMobile } from '../../shared/ui/useIsMobile'
import { SettingsList } from './SettingsList'
import { SettingsSheet } from './SettingsSheet'
import { SettingsEmpty, SettingsError, SettingsLoading } from './SettingsStates'
import { SettingsTable } from './SettingsTable'
import { rowsValues } from './settingsForm'
import type { SettingsFormValues } from './settingsForm'
import type {
  GeneralDefaultsActions,
  GeneralDefaultsData,
  GeneralDefaultsViewProps,
  SettingErrors,
  SettingRowData,
  SettingsGroup,
} from './types'

const EMPTY_FIELD_ERRORS: SettingErrors = {}

interface RestoreControl {
  restoring: boolean
  onRestore: (key: string) => void
}

interface GroupsProps {
  groups: readonly SettingsGroup[]
  form: UseFormReturnType<SettingsFormValues>
  canEdit: boolean
  isMobile: boolean
  fieldErrors: SettingErrors
  onChange: (key: string, value: string) => void
  restore: RestoreControl
  onOpen: (key: string) => void
}

function Groups(props: GroupsProps): ReactElement {
  return (
    <Stack gap="xl">
      {props.groups.map((group) => (
        <Stack key={group.key} gap="sm">
          <Title order={2}>{group.title}</Title>
          {props.isMobile ? (
            <SettingsList group={group} canEdit={props.canEdit} onOpen={props.onOpen} />
          ) : (
            <SettingsTable
              group={group}
              form={props.form}
              canEdit={props.canEdit}
              restoring={props.restore.restoring}
              fieldErrors={props.fieldErrors}
              onChange={props.onChange}
              onRestore={props.restore.onRestore}
            />
          )}
        </Stack>
      ))}
    </Stack>
  )
}

interface BodyProps {
  data: GeneralDefaultsData
  form: UseFormReturnType<SettingsFormValues>
  state: ViewState
  actions: GeneralDefaultsActions
}

function SettingsBody({ data, form, state, actions }: BodyProps): ReactElement {
  if (data.status === 'pending') {
    return <SettingsLoading />
  }
  if (data.status === 'error') {
    return <SettingsError onRetry={actions.onRetry} />
  }
  const rows = data.groups.flatMap((group) => group.rows)
  if (rows.length === 0) {
    return <SettingsEmpty />
  }
  return (
    <Groups
      groups={data.groups}
      form={form}
      canEdit={data.canEdit}
      isMobile={state.isMobile}
      fieldErrors={state.fieldErrors}
      onChange={actions.onChange}
      restore={{ restoring: actions.restoring === true, onRestore: state.restoreOne }}
      onOpen={state.openSheet}
    />
  )
}

function RestoreAllAction({
  disabled,
  onClick,
}: {
  disabled: boolean
  onClick: () => void
}): ReactElement {
  const { t } = useTranslation()
  return (
    <Button
      variant="default"
      leftSection={<IconArrowBackUp size="var(--app-size-icon)" />}
      disabled={disabled}
      onClick={onClick}
    >
      {t('settings.restoreAll')}
    </Button>
  )
}

interface ViewState {
  isMobile: boolean
  fieldErrors: SettingErrors
  showRestoreAll: boolean
  sheetRow: SettingRowData | null
  openRestoreAll: () => void
  openSheet: (key: string) => void
  closeSheet: () => void
  restoreOne: (key: string) => void
}

function openRestoreAllConfirm(t: TFunction, onConfirm: () => void): void {
  modals.openConfirmModal({
    title: t('settings.restoreAllTitle'),
    children: <Text size="sm">{t('settings.restoreAllBody')}</Text>,
    labels: {
      confirm: t('settings.restoreAllConfirm'),
      cancel: t('common.cancel'),
    },
    confirmProps: { color: 'danger' },
    onConfirm,
  })
}

function useSettingsView(props: GeneralDefaultsViewProps): ViewState {
  const { t } = useTranslation()
  const isMobile = useIsMobile()
  const [sheetKey, setSheetKey] = useState<string | null>(null)
  const { data, actions } = props
  const rows = data.groups.flatMap((group) => group.rows)
  const fieldErrors = data.fieldErrors ?? EMPTY_FIELD_ERRORS
  const overrides = rows.filter((row) => row.source === SettingSource.SPACE).length
  const sheetRow = rows.find((row) => row.key === sheetKey) ?? null

  return {
    isMobile,
    fieldErrors,
    sheetRow,
    showRestoreAll: data.status === 'success' && data.canEdit && overrides > 0,
    openRestoreAll: () => {
      openRestoreAllConfirm(t, actions.onRestoreAll)
    },
    openSheet: (key) => {
      setSheetKey(key)
    },
    closeSheet: () => {
      setSheetKey(null)
    },
    restoreOne: (key) => {
      setSheetKey(null)
      actions.onRestore(key)
    },
  }
}

interface SurfaceProps {
  viewProps: GeneralDefaultsViewProps
  form: UseFormReturnType<SettingsFormValues>
  state: ViewState
}

function SettingsContent({ viewProps, form, state }: SurfaceProps): ReactElement {
  const sheetRow = state.sheetRow
  return (
    <>
      <SettingsBody data={viewProps.data} form={form} state={state} actions={viewProps.actions} />
      <SettingsSheet
        row={sheetRow}
        form={form}
        canEdit={viewProps.data.canEdit}
        restoring={viewProps.actions.restoring === true}
        error={sheetRow === null ? undefined : state.fieldErrors[sheetRow.path ?? sheetRow.key]}
        onChange={viewProps.actions.onChange}
        onRestore={state.restoreOne}
        onClose={state.closeSheet}
      />
    </>
  )
}

interface EmbeddedSurfaceProps {
  content: ReactElement
  restoreAll: ReactElement | undefined
}

function EmbeddedSurface({ content, restoreAll }: EmbeddedSurfaceProps): ReactElement {
  const { t } = useTranslation()

  return (
    <Stack gap="lg">
      <Group justify="space-between" align="flex-start" gap="md" wrap="wrap">
        <Title order={2}>{t('settings.title')}</Title>
        {restoreAll}
      </Group>
      {content}
    </Stack>
  )
}

function GeneralDefaultsSurface({ viewProps, form, state }: SurfaceProps): ReactElement {
  const { t } = useTranslation()
  const restoreAll = state.showRestoreAll ? (
    <RestoreAllAction
      disabled={viewProps.actions.restoring === true}
      onClick={state.openRestoreAll}
    />
  ) : undefined
  const content = <SettingsContent viewProps={viewProps} form={form} state={state} />
  if (viewProps.data.embedded === true) {
    return <EmbeddedSurface content={content} restoreAll={restoreAll} />
  }

  return (
    <PageFrame title={t('settings.title')} actions={restoreAll}>
      {content}
    </PageFrame>
  )
}

function FormView(
  props: GeneralDefaultsViewProps & { form: UseFormReturnType<SettingsFormValues> },
): ReactElement {
  const state = useSettingsView(props)
  return <GeneralDefaultsSurface viewProps={props} form={props.form} state={state} />
}

function LocalFormView(props: GeneralDefaultsViewProps): ReactElement {
  const rows = props.data.groups.flatMap((group) => group.rows)
  const form = useForm<SettingsFormValues>({ initialValues: rowsValues(rows) })
  return <FormView data={props.data} actions={props.actions} form={form} />
}

export function GeneralDefaultsView(props: GeneralDefaultsViewProps): ReactElement {
  if (props.form === undefined) {
    return <LocalFormView data={props.data} actions={props.actions} />
  }
  return <FormView data={props.data} actions={props.actions} form={props.form} />
}
