import { NumberInput, Select, Text, TextInput } from '@mantine/core'
import type { UseFormReturnType } from '@mantine/form'
import type { KeyboardEvent, ReactElement, ReactNode } from 'react'
import type { SettingsFormValues } from './settingsForm'
import { SettingKind } from './types'
import type { SettingRowData } from './types'

type SettingsForm = UseFormReturnType<SettingsFormValues>

interface SettingFieldProps {
  row: SettingRowData
  form: SettingsForm
  error?: ReactNode
  onChange: (key: string, value: string) => void
}

interface FieldControl {
  value: string
  error: ReactNode
  change: (next: string) => void
  commit: () => void
  select: (next: string) => void
}

function fieldPath(row: SettingRowData): string {
  return row.path ?? row.key
}

function fieldControl(
  row: SettingRowData,
  form: SettingsForm,
  error: ReactNode,
  onChange: (key: string, value: string) => void,
): FieldControl {
  const path = fieldPath(row)
  const current = (): string => form.getValues()[path] ?? row.value
  const change = (next: string): void => {
    form.clearFieldError(path)
    form.setFieldValue(path, next)
  }
  return {
    value: current(),
    error: error ?? form.errors[path],
    change,
    commit: () => {
      if (form.isDirty(path)) {
        onChange(row.key, current())
      }
    },
    select: (next) => {
      change(next)
      if (next !== row.value) {
        onChange(row.key, next)
      }
    },
  }
}

function unitSection(row: SettingRowData): ReactElement | undefined {
  if (row.unit === undefined) {
    return undefined
  }
  return (
    <Text size="xs" c="dimmed">
      {row.unit}
    </Text>
  )
}

function enterCommits(event: KeyboardEvent<HTMLInputElement>, commit: () => void): void {
  if (event.key === 'Enter') {
    commit()
  }
}

function TextSetting({ row, form, error, onChange }: SettingFieldProps): ReactElement {
  const control = fieldControl(row, form, error, onChange)
  return (
    <TextInput
      aria-label={row.label}
      value={control.value}
      rightSection={unitSection(row)}
      error={control.error}
      onChange={(event) => {
        control.change(event.currentTarget.value)
      }}
      onBlur={control.commit}
      onKeyDown={(event) => {
        enterCommits(event, control.commit)
      }}
    />
  )
}

function NumberSetting({ row, form, error, onChange }: SettingFieldProps): ReactElement {
  const control = fieldControl(row, form, error, onChange)
  return (
    <NumberInput
      aria-label={row.label}
      value={control.value}
      {...(row.min === undefined ? {} : { min: row.min })}
      {...(row.max === undefined ? {} : { max: row.max })}
      clampBehavior="none"
      allowDecimal={false}
      rightSection={unitSection(row)}
      error={control.error}
      onChange={(value) => {
        control.change(String(value))
      }}
      onBlur={control.commit}
      onKeyDown={(event) => {
        enterCommits(event, control.commit)
      }}
    />
  )
}

function SelectSetting({ row, form, error, onChange }: SettingFieldProps): ReactElement {
  const control = fieldControl(row, form, error, onChange)
  const options = (row.options ?? []).map((option) => ({
    value: option.value,
    label: option.label,
  }))

  return (
    <Select
      aria-label={row.label}
      data={options}
      value={control.value}
      allowDeselect={false}
      error={control.error}
      onChange={(value) => {
        if (value !== null) {
          control.select(value)
        }
      }}
    />
  )
}

export function SettingField(props: SettingFieldProps): ReactElement {
  if (props.row.kind === SettingKind.SELECT) {
    return <SelectSetting {...props} />
  }
  if (props.row.kind === SettingKind.NUMBER) {
    return <NumberSetting {...props} />
  }
  return <TextSetting {...props} />
}
