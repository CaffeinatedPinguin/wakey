import { Alert } from '@mantine/core'
import { modals } from '@mantine/modals'
import { useSearch } from '@tanstack/react-router'
import type { TFunction } from 'i18next'
import type { Dispatch, ReactElement, SetStateAction } from 'react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { ChecksSearch } from './api/checks.search'
import { ChecksListView } from './list/ChecksListView'
import { MissingSpaceState } from './list/ListStates'
import type { ChecksListViewProps } from './list/ChecksListView'
import { SelectionMode } from './list/types'
import type { SelectionState } from './list/types'
import { useChecksBulkActions } from './useChecksBulkActions'
import type { ChecksBulkActions } from './useChecksBulkActions'
import { useChecksData } from './useChecksData'
import type { ChecksPageData } from './useChecksData'
import { useChecksNavigation } from './useChecksNavigation'
import type { ChecksNavigation } from './useChecksNavigation'

const NO_SELECTION: SelectionState = { mode: SelectionMode.NONE, ids: [] }

function openDeleteConfirm(t: TFunction, count: number, run: () => void): void {
  modals.openConfirmModal({
    title: t('checks.page.delete.title'),
    children: t('checks.page.delete.body', { count }),
    labels: {
      confirm: t('checks.page.delete.confirm'),
      cancel: t('checks.page.delete.cancel'),
    },
    confirmProps: { color: 'danger' },
    onConfirm: run,
  })
}

interface ChecksPageContentProps {
  space: string
  search: ChecksSearch
}

interface ViewPropsArgs {
  data: ChecksPageData
  bulk: ChecksBulkActions
  navigation: ChecksNavigation
  selection: SelectionState
  setSelection: Dispatch<SetStateAction<SelectionState>>
}

function buildViewProps(args: ViewPropsArgs): ChecksListViewProps {
  const { data, bulk, navigation, selection, setSelection } = args
  return {
    data: {
      rows: data.rows,
      facets: data.facets,
      filters: data.filters,
      selection,
      totalCount: data.totalCount,
      status: data.status,
      hasActiveFilters: data.hasActiveFilters,
      hasNextPage: data.hasNextPage,
      bulkRunning: bulk.running,
    },
    actions: {
      onFiltersChange: (filters) => {
        setSelection(NO_SELECTION)
        navigation.onFiltersChange(filters)
      },
      onSelectionChange: setSelection,
      onBulkAction: (action) => {
        bulk.onBulkAction(action, selection)
      },
      onRowAction: bulk.onRowAction,
      onLoadMore: data.loadMore,
      onRetry: data.retry,
      onClearFilters: () => {
        setSelection(NO_SELECTION)
        navigation.onClearFilters()
      },
    },
  }
}

function ChecksPageContent({ space, search }: ChecksPageContentProps): ReactElement {
  const { t } = useTranslation()
  const data = useChecksData(space, search)
  const navigation = useChecksNavigation()
  const [selection, setSelection] = useState<SelectionState>(NO_SELECTION)
  const bulk = useChecksBulkActions({
    space,
    filters: data.apiFilters,
    totalCount: data.totalCount,
    onFinished: () => {
      setSelection(NO_SELECTION)
    },
    confirmDelete: (count, run) => {
      openDeleteConfirm(t, count, run)
    },
  })
  const viewProps = buildViewProps({ data, bulk, navigation, selection, setSelection })

  return (
    <>
      {bulk.message === null ? null : (
        <Alert color="yellow" mb="sm">
          {bulk.message}
        </Alert>
      )}
      <ChecksListView {...viewProps} />
    </>
  )
}

export function ChecksPage(): ReactElement {
  // The /checks route validates the filters and the panel route validates the
  // space; both are typed here.
  const search = useSearch({ from: '/panel/checks' })
  const { space, ...filters } = search
  if (space === undefined) {
    return <MissingSpaceState />
  }
  return <ChecksPageContent space={space} search={filters} />
}
