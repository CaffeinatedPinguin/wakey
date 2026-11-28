import type { TFunction } from 'i18next'
import type { SettingOption, SettingRowData, SettingsGroup } from './types'
import { SettingGroup, SettingType, SpaceRole } from '../../shared/api/generated/enums'
import type { SpaceAccess, SpaceSetting } from './api/settings.schemas'
import { settingPath } from './settingsForm'

// Only labels live in i18n; a key without a translation is shown as it arrives.
function labelFor(key: string, t: TFunction): string {
  return t(`settings.keys.${key}`, { defaultValue: key })
}

function optionsFor(setting: SpaceSetting, t: TFunction): readonly SettingOption[] {
  const values = setting.options ?? []
  return values.map((value) => ({
    value,
    label: t(`settings.options.${setting.key}.${value}`, { defaultValue: value }),
  }))
}

function toRow(setting: SpaceSetting, t: TFunction): SettingRowData {
  const unit = setting.unit ?? undefined
  const min = setting.min ?? undefined
  const max = setting.max ?? undefined
  return {
    key: setting.key,
    path: settingPath(setting.key),
    label: labelFor(setting.key, t),
    value: setting.value,
    source: setting.source,
    type: setting.type,
    ...(unit === undefined ? {} : { unit }),
    ...(setting.type === SettingType.ENUM ? { options: optionsFor(setting, t) } : {}),
    ...(min === undefined ? {} : { min }),
    ...(max === undefined ? {} : { max }),
  }
}

function rowsFor(
  group: SettingGroup,
  settings: readonly SpaceSetting[],
  t: TFunction,
): SettingRowData[] {
  return settings.filter((setting) => setting.group === group).map((setting) => toRow(setting, t))
}

export function buildSettingsGroups(
  settings: readonly SpaceSetting[],
  t: TFunction,
): SettingsGroup[] {
  return Object.values(SettingGroup).map((group) => ({
    key: group,
    title: t(`settings.groups.${group}`),
    rows: rowsFor(group, settings, t),
  }))
}

export function canEditSpace(access: SpaceAccess | undefined, isAdmin: boolean): boolean {
  if (access === undefined) {
    return false
  }
  return isAdmin || access.role === SpaceRole.EDITOR
}
