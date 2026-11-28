import { Alert } from '@mantine/core'
import type { QueryStatus } from '@tanstack/react-query'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { useSpaceSettings } from './api/settings.queries'
import type { SpaceAccess, SpaceSetting } from './api/settings.schemas'
import { GeneralDefaultsView } from './GeneralDefaultsView'
import { buildSettingsGroups, canEditSpace } from './settingsModel'
import { useSettingsEditor } from './useSettingsEditor'

export interface SettingsPageProps {
  spaceSlug: string | undefined
  access: SpaceAccess | undefined
  isAdmin: boolean
  accessLoading: boolean
}

const noChange = (): void => undefined

function settingsStatus(status: QueryStatus, accessLoading: boolean): QueryStatus {
  return status === 'success' && accessLoading ? 'pending' : status
}

function RestoreErrorAlert({ message }: { message: string | null }): ReactElement | null {
  if (message === null) {
    return null
  }
  return (
    <Alert color="danger" mb="sm">
      {message}
    </Alert>
  )
}

interface StatusViewProps {
  status: QueryStatus
  accessLoading: boolean
  canEdit: boolean
  onRetry: () => void
}

function SettingsStatusView(props: StatusViewProps): ReactElement {
  return (
    <GeneralDefaultsView
      data={{
        groups: [],
        status: settingsStatus(props.status, props.accessLoading),
        canEdit: props.canEdit,
        embedded: true,
      }}
      actions={{
        onChange: noChange,
        onRestore: noChange,
        onRestoreAll: noChange,
        onRetry: props.onRetry,
      }}
    />
  )
}

interface SettingsEditorProps {
  slug: string
  settings: SpaceSetting[]
  access: SpaceAccess | undefined
  isAdmin: boolean
  accessLoading: boolean
}

function SettingsEditor(props: SettingsEditorProps): ReactElement {
  const { t } = useTranslation()
  const editor = useSettingsEditor(props.slug, props.settings)
  const groups = buildSettingsGroups(props.settings, t)

  return (
    <>
      <RestoreErrorAlert message={editor.restoreError} />
      <GeneralDefaultsView
        form={editor.form}
        data={{
          groups,
          status: settingsStatus('success', props.accessLoading),
          canEdit: canEditSpace(props.access, props.isAdmin),
          fieldErrors: editor.form.errors,
          embedded: true,
        }}
        actions={{
          onChange: editor.commit,
          onRestore: editor.restore,
          onRestoreAll: editor.restoreAll,
          onRetry: noChange,
          restoring: editor.restoring,
        }}
      />
    </>
  )
}

export function SettingsPage(props: SettingsPageProps): ReactElement {
  const settings = useSpaceSettings(props.spaceSlug)
  const canEdit = canEditSpace(props.access, props.isAdmin)

  if (props.spaceSlug !== undefined && settings.status === 'success') {
    return (
      <SettingsEditor
        slug={props.spaceSlug}
        settings={settings.data}
        access={props.access}
        isAdmin={props.isAdmin}
        accessLoading={props.accessLoading}
      />
    )
  }

  return (
    <SettingsStatusView
      status={settings.status}
      accessLoading={props.accessLoading}
      canEdit={canEdit}
      onRetry={() => {
        void settings.refetch()
      }}
    />
  )
}
