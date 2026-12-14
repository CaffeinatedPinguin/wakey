import { createRoute } from '@tanstack/react-router'
import {
  ActiveSessionsSettingsSectionView,
  ApiTokensSettingsSectionView,
  GeneralSettingsSectionView,
  SettingsSectionView,
} from '../app/shell/sectionViews'
import { panelRoute } from './panel'

export const settingsRoute = createRoute({
  getParentRoute: () => panelRoute,
  path: '/settings',
  component: SettingsSectionView,
})

export const settingsIndexRoute = createRoute({
  getParentRoute: () => settingsRoute,
  path: '/',
  component: GeneralSettingsSectionView,
})

export const settingsTokensRoute = createRoute({
  getParentRoute: () => settingsRoute,
  path: 'tokens',
  component: ApiTokensSettingsSectionView,
})

export const settingsSessionsRoute = createRoute({
  getParentRoute: () => settingsRoute,
  path: 'sessions',
  component: ActiveSessionsSettingsSectionView,
})

export const settingsRoutes = settingsRoute.addChildren([
  settingsIndexRoute,
  settingsTokensRoute,
  settingsSessionsRoute,
])
