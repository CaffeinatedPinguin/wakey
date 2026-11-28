import {
  queryOptions,
  skipToken,
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query'
import type { QueryClient, UseMutationResult, UseQueryResult } from '@tanstack/react-query'
import {
  deleteSpaceSetting,
  fetchSpaceSettings,
  resetAllSpaceSettings,
  updateSpaceSetting,
} from './settings.api'
import type { SettingChange } from './settings.api'
import type { SpaceSetting } from './settings.schemas'

const SETTINGS_KEY = 'settings'
const SETTINGS_MUTATION_SCOPE = { id: 'settings-change' }
export const restoreMutationKey = ['settings', 'restore'] as const

export const settingsQueryKeys = {
  space: (slug: string) => [SETTINGS_KEY, 'bySpace', slug] as const,
}

function invalidateSettings(queryClient: QueryClient, slug: string): void {
  void queryClient.invalidateQueries({ queryKey: settingsQueryKeys.space(slug) })
}

function spaceSettingsQueryOptions(slug: string | undefined) {
  return queryOptions({
    queryKey: settingsQueryKeys.space(slug ?? ''),
    queryFn: slug === undefined ? skipToken : ({ signal }) => fetchSpaceSettings(slug, signal),
  })
}

export function useSpaceSettings(slug: string | undefined): UseQueryResult<SpaceSetting[]> {
  return useQuery(spaceSettingsQueryOptions(slug))
}

export function useChangeSetting(slug: string): UseMutationResult<void, Error, SettingChange> {
  const queryClient = useQueryClient()
  return useMutation({
    // A save of one setting waits for the previous save, so a late response
    // cannot overwrite a newer value.
    scope: SETTINGS_MUTATION_SCOPE,
    mutationFn: (change: SettingChange) => updateSpaceSetting(slug, change),
    onSuccess: () => {
      invalidateSettings(queryClient, slug)
    },
  })
}

export function useRestoreSetting(slug: string): UseMutationResult<void, Error, string> {
  const queryClient = useQueryClient()
  return useMutation({
    scope: SETTINGS_MUTATION_SCOPE,
    mutationKey: restoreMutationKey,
    mutationFn: (key: string) => deleteSpaceSetting(slug, key),
    onSettled: () => {
      invalidateSettings(queryClient, slug)
    },
  })
}

export function useRestoreAllSettings(slug: string): UseMutationResult<void, Error, void> {
  const queryClient = useQueryClient()
  return useMutation({
    scope: SETTINGS_MUTATION_SCOPE,
    mutationKey: restoreMutationKey,
    mutationFn: () => resetAllSpaceSettings(slug),
    onSettled: () => {
      invalidateSettings(queryClient, slug)
    },
  })
}
