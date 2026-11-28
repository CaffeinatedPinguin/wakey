import type { UseFormReturnType } from '@mantine/form'
import type { QueryStatus } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import type { SettingSource } from '../../shared/api/generated/enums'
import type { SettingsFormValues } from './settingsForm'

export type { SettingSource } from '../../shared/api/generated/enums'

export const SettingKind = {
  TEXT: 'text',
  SELECT: 'select',
  NUMBER: 'number',
} as const
export type SettingKind = (typeof SettingKind)[keyof typeof SettingKind]

export interface SettingOption {
  value: string
  label: string
}

export interface SettingRowData {
  key: string
  path?: string
  label: string
  value: string
  source: SettingSource
  overriddenValue?: string
  kind: SettingKind
  options?: readonly SettingOption[]
  unit?: string
  min?: number
  max?: number
}

export interface SettingsGroup {
  key: string
  title: string
  rows: readonly SettingRowData[]
}

export type SettingErrors = Readonly<Record<string, ReactNode>>

export interface GeneralDefaultsData {
  groups: readonly SettingsGroup[]
  status: QueryStatus
  canEdit: boolean
  fieldErrors?: SettingErrors
  embedded?: boolean
}

export interface GeneralDefaultsActions {
  onChange: (key: string, value: string) => void
  onRestore: (key: string) => void
  onRestoreAll: () => void
  onRetry: () => void
  restoring?: boolean
}

export interface GeneralDefaultsViewProps {
  data: GeneralDefaultsData
  actions: GeneralDefaultsActions
  form?: UseFormReturnType<SettingsFormValues>
}
