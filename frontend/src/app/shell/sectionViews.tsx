import { Button, Group, Stack } from '@mantine/core'
import { Link, Outlet, getRouteApi } from '@tanstack/react-router'
import type { CSSProperties, ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { useMe } from '../../features/auth'
import { SettingsPage } from '../../features/settings'
import { useSpace } from '../../features/spaces'
import { ActiveSessionsTab } from '../../features/sessions'
import { ApiTokensTab } from '../../features/tokens'
import { PageFrame } from '../../shared/ui/PageFrame'
import { EmptySectionView } from './EmptySectionView'
import { incidentsSection, statusPagesSection } from './panelNavigation'

const panelRoute = getRouteApi('/panel')

const settingsTabs = [
  { to: '/settings', labelKey: 'settings.tabs.general' },
  { to: '/settings/tokens', labelKey: 'settings.tabs.tokens' },
  { to: '/settings/sessions', labelKey: 'settings.tabs.sessions' },
] as const

const tabStyle: CSSProperties = {
  display: 'flex',
  alignItems: 'center',
  minHeight: 'var(--app-size-control-touch)',
  paddingInline: 'var(--app-space-12)',
  borderRadius: 'var(--app-radius-control)',
  color: 'var(--app-color-text-muted)',
  textDecoration: 'none',
}

const activeTabStyle: CSSProperties = {
  color: 'var(--app-color-nav-active-text)',
  background: 'var(--app-color-nav-active-bg)',
}

export function IncidentsSectionView(): ReactElement {
  return <EmptySectionView section={incidentsSection} />
}

export function StatusPagesSectionView(): ReactElement {
  return <EmptySectionView section={statusPagesSection} />
}

function SettingsTabs(): ReactElement {
  const { t } = useTranslation()

  return (
    <Group gap="xs">
      {settingsTabs.map(({ to, labelKey }) => (
        <Link
          key={to}
          to={to}
          style={tabStyle}
          activeProps={{ style: activeTabStyle }}
          activeOptions={{ exact: true }}
        >
          {t(labelKey)}
        </Link>
      ))}
    </Group>
  )
}

export function SettingsSectionView(): ReactElement {
  const { t } = useTranslation()

  return (
    <PageFrame title={t('common.nav.settings')}>
      <Stack gap="md">
        <Button component={Link} to="/" variant="subtle">
          {t('common.section.backToOverview')}
        </Button>
        <SettingsTabs />
        <Outlet />
      </Stack>
    </PageFrame>
  )
}

export function GeneralSettingsSectionView(): ReactElement {
  const spaceSlug = panelRoute.useSearch({ select: (search) => search.space })
  // The settings page reuses the one space request of the shell, so its schema
  // and its query key stay in one place.
  const space = useSpace(spaceSlug)
  const me = useMe()

  return (
    <SettingsPage
      spaceSlug={spaceSlug}
      access={space.data}
      accessLoading={space.isPending}
      isAdmin={me.data.admin}
    />
  )
}

export function ApiTokensSettingsSectionView(): ReactElement {
  const spaceSlug = panelRoute.useSearch({ select: (search) => search.space })
  const space = useSpace(spaceSlug)
  const me = useMe()

  const tabProps = { spaceSlug, role: space.data?.role ?? null, isAdmin: me.data.admin }

  return <ApiTokensTab {...tabProps} />
}

export function ActiveSessionsSettingsSectionView(): ReactElement {
  return <ActiveSessionsTab />
}
