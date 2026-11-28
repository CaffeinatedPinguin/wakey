import type { UseFormReturnType } from '@mantine/form'
import { Button, Drawer, Group, Stack } from '@mantine/core'
import { IconArrowBackUp } from '@tabler/icons-react'
import type { ReactElement, ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { SettingSource } from '../../shared/api/generated/enums'
import { SettingField } from './SettingField'
import type { SettingsFormValues } from './settingsForm'
import { sheetStyles } from '../../shared/theme/mantine/styles'
import type { SettingRowData } from './types'

interface SettingsSheetProps {
  row: SettingRowData | null
  form: UseFormReturnType<SettingsFormValues>
  canEdit: boolean
  restoring: boolean
  error: ReactNode
  onChange: (key: string, value: string) => void
  onRestore: (key: string) => void
  onClose: () => void
}

function SheetActions(props: SettingsSheetProps): ReactElement {
  const { t } = useTranslation()
  const { row } = props
  if (row === null) {
    return <></>
  }

  return (
    <Group justify="space-between">
      {props.canEdit && row.source === SettingSource.SPACE ? (
        <Button
          variant="subtle"
          disabled={props.restoring}
          leftSection={<IconArrowBackUp size="var(--app-size-icon)" />}
          onClick={() => {
            props.onRestore(row.key)
          }}
        >
          {t('settings.restore')}
        </Button>
      ) : (
        <span />
      )}
      <Button variant="default" onClick={props.onClose}>
        {t('settings.done')}
      </Button>
    </Group>
  )
}

export function SettingsSheet(props: SettingsSheetProps): ReactElement {
  const { t } = useTranslation()
  const { row } = props

  return (
    <Drawer
      opened={row !== null}
      onClose={props.onClose}
      position="bottom"
      size="auto"
      title={row === null ? undefined : t('settings.mobileEditTitle', { label: row.label })}
      styles={sheetStyles}
    >
      {row === null ? null : (
        <Stack gap="md">
          <SettingField row={row} form={props.form} error={props.error} onChange={props.onChange} />
          <SheetActions {...props} />
        </Stack>
      )}
    </Drawer>
  )
}
