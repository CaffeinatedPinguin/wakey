import type { UseFormReturnType } from '@mantine/form'
import { Table } from '@mantine/core'
import type { ReactElement, ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import type { SettingsFormValues } from './settingsForm'
import { SettingRow } from './SettingRow'
import type { SettingErrors, SettingRowData, SettingsGroup } from './types'

interface SettingsTableProps {
  group: SettingsGroup
  form: UseFormReturnType<SettingsFormValues>
  canEdit: boolean
  restoring: boolean
  fieldErrors: SettingErrors
  onChange: (key: string, value: string) => void
  onRestore: (key: string) => void
}

function errorFor(row: SettingRowData, fieldErrors: SettingErrors): ReactNode {
  return fieldErrors[row.path ?? row.key]
}

export function SettingsTable(props: SettingsTableProps): ReactElement {
  const { t } = useTranslation()

  return (
    <Table>
      <Table.Thead>
        <Table.Tr>
          <Table.Th>{t('settings.columns.setting')}</Table.Th>
          <Table.Th>{t('settings.columns.value')}</Table.Th>
          <Table.Th>{t('settings.columns.source')}</Table.Th>
          <Table.Th>{t('settings.columns.action')}</Table.Th>
        </Table.Tr>
      </Table.Thead>
      <Table.Tbody>
        {props.group.rows.map((row) => (
          <SettingRow
            key={row.key}
            row={row}
            form={props.form}
            canEdit={props.canEdit}
            restoring={props.restoring}
            error={errorFor(row, props.fieldErrors)}
            onChange={props.onChange}
            onRestore={props.onRestore}
          />
        ))}
      </Table.Tbody>
    </Table>
  )
}
