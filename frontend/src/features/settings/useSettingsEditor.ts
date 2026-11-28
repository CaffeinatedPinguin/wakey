import { useForm } from '@mantine/form'
import type { UseFormReturnType } from '@mantine/form'
import { useQueryClient } from '@tanstack/react-query'
import type { TFunction } from 'i18next'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { apiErrorMessage } from '../../shared/api/formErrors'
import type { SpaceSetting } from './api/settings.schemas'
import {
  restoreMutationKey,
  useChangeSetting,
  useRestoreAllSettings,
  useRestoreSetting,
} from './api/settings.queries'
import {
  isRetryableSettingError,
  settingsValues,
  settingErrorMessage,
  settingPath,
} from './settingsForm'
import type { SettingsFormValues } from './settingsForm'

type SettingsChange = ReturnType<typeof useChangeSetting>

interface SettingsEditorState {
  form: UseFormReturnType<SettingsFormValues>
  commit: (key: string, value: string) => void
  restoreError: string | null
  restoring: boolean
  restore: (key: string) => void
  restoreAll: () => void
}

interface CommitArgs {
  key: string
  value: string
  settings: readonly SpaceSetting[]
  form: UseFormReturnType<SettingsFormValues>
  change: SettingsChange
  t: TFunction
}

function oneSetting(settings: readonly SpaceSetting[], key: string): SpaceSetting | undefined {
  return settings.find((setting) => setting.key === key)
}

function commitSetting({ key, value, settings, form, change, t }: CommitArgs): void {
  const path = settingPath(key)
  const setting = oneSetting(settings, key)
  if (!form.isDirty(path)) {
    return
  }
  if (change.isPending && change.variables.key === key && change.variables.value === value) {
    return
  }
  if (value.trim() === '') {
    form.setFieldValue(path, setting?.value ?? '')
    form.setFieldError(path, t('settings.fieldError.required'))
    form.setDirty({ [path]: false })
    return
  }
  change.mutate(
    { key, value },
    {
      onSuccess: () => {
        form.clearFieldError(path)
        form.resetDirty()
      },
      onError: (error) => {
        const message = settingErrorMessage(form, error, t, setting?.unit ?? undefined)
        if (message !== null) {
          form.setFieldError(path, message)
        }
        if (!isRetryableSettingError(error)) {
          form.setDirty({ [path]: false })
        }
      },
    },
  )
}

function useSettingsChanges(
  slug: string,
  settings: readonly SpaceSetting[],
  form: UseFormReturnType<SettingsFormValues>,
): (key: string, value: string) => void {
  const { t } = useTranslation()
  const change = useChangeSetting(slug)
  return (key, value) => {
    commitSetting({ key, value, settings, form, change, t })
  }
}

function useSettingsRestores(slug: string) {
  const { t } = useTranslation()
  const queryClient = useQueryClient()
  const [restoreError, setRestoreError] = useState<string | null>(null)
  const restore = useRestoreSetting(slug)
  const restoreAll = useRestoreAllSettings(slug)
  const onError = (error: Error): void => {
    setRestoreError(apiErrorMessage(t, error))
  }
  const busy = (): boolean => queryClient.isMutating({ mutationKey: restoreMutationKey }) > 0

  return {
    restoreError,
    restoring: restore.isPending || restoreAll.isPending,
    restore: (key: string) => {
      if (busy()) {
        return
      }
      setRestoreError(null)
      restore.mutate(key, { onError })
    },
    restoreAll: () => {
      if (busy()) {
        return
      }
      setRestoreError(null)
      restoreAll.mutate(undefined, { onError })
    },
  }
}

function useSyncSettingsForm(
  form: UseFormReturnType<SettingsFormValues>,
  settings: readonly SpaceSetting[],
): void {
  const synced = useRef(settings)
  useEffect(() => {
    if (synced.current === settings) {
      return
    }
    synced.current = settings
    const values = settingsValues(settings)
    const dirtyValues = Object.keys(values)
      .filter((path) => form.isDirty(path))
      .map((path) => [path, form.getValues()[path]] as const)
    form.setInitialValues(values)
    form.setValues({ ...values, ...Object.fromEntries(dirtyValues) })
  }, [form, settings])
}

export function useSettingsEditor(slug: string, settings: SpaceSetting[]): SettingsEditorState {
  const form = useForm<SettingsFormValues>({ initialValues: settingsValues(settings) })
  useSyncSettingsForm(form, settings)
  return {
    form,
    commit: useSettingsChanges(slug, settings, form),
    ...useSettingsRestores(slug),
  }
}
