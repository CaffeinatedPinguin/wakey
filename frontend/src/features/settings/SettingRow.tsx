import type { UseFormReturnType } from '@mantine/form'
import { Button, Table, Text } from '@mantine/core'
import { IconArrowBackUp } from '@tabler/icons-react'
import type { ReactElement, ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { SettingSource } from '../../shared/api/generated/enums'
import { displayValue } from './format'
import type { SettingsFormValues } from './settingsForm'
import { SourceBadge } from './SourceBadge'
import { SettingField } from './SettingField'
import type { SettingRowData } from './types'

interface SettingRowProps {
  row: SettingRowData
  form: UseFormReturnType<SettingsFormValues>
  canEdit: boolean
  restoring: boolean
  error: ReactNode
  onChange: (key: string, value: string) => void
  onRestore: (key: string) => void
}

export function SettingRow(props: SettingRowProps): ReactElement {
  const { t, i18n } = useTranslation()
  const { row } = props

  return (
    <Table.Tr>
      <Table.Td>{row.label}</Table.Td>
      <Table.Td>
        {props.canEdit ? (
          <SettingField row={row} form={props.form} error={props.error} onChange={props.onChange} />
        ) : (
          <Text component="span">{displayValue(row, i18n.language)}</Text>
        )}
      </Table.Td>
      <Table.Td>
        <SourceBadge source={row.source} overriddenValue={row.overriddenValue} />
      </Table.Td>
      <Table.Td>
        {props.canEdit && row.source === SettingSource.SPACE ? (
          <Button
            variant="subtle"
            size="compact-sm"
            disabled={props.restoring}
            leftSection={<IconArrowBackUp size="var(--app-size-icon)" />}
            onClick={() => {
              props.onRestore(row.key)
            }}
          >
            {t('settings.restore')}
          </Button>
        ) : null}
      </Table.Td>
    </Table.Tr>
  )
}
