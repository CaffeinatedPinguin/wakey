import { contract } from '../../../shared/api/generated/contract'
import { serverClient } from '../../../shared/api/instances'
import { operationPath } from '../../../shared/api/operationPath'
import { PausedReason } from '../../../shared/api/generated/enums'
import type { BulkChecksRequest, ListChecksQuery } from '../../../shared/api/generated/types'
import {
  bulkChecksResponseSchema,
  checkSchema,
  checksPageSchema,
  stateCountsSchema,
} from './checks.schemas'
import type { BulkChecksResult, CheckPage, CheckRecord, StateCounts } from './checks.schemas'

const CHECK_PAGE_LIMIT = 50

// Paging is owned by the list query; every other contract parameter is a filter.
export type CheckApiFilters = Omit<ListChecksQuery, 'limit' | 'cursor'>

function listParams(cursor: string | undefined, filters: CheckApiFilters): ListChecksQuery {
  return {
    limit: CHECK_PAGE_LIMIT,
    ...(cursor === undefined ? {} : { cursor }),
    ...filters,
  }
}

export async function fetchChecks(
  slug: string,
  filters: CheckApiFilters,
  cursor: string | undefined,
  signal?: AbortSignal,
): Promise<CheckPage> {
  const response = await serverClient.get<unknown>(
    operationPath(contract.listChecks.path, { slug }),
    {
      params: listParams(cursor, filters),
      ...(signal === undefined ? {} : { signal }),
    },
  )
  return checksPageSchema.parse(response.data)
}

export async function fetchCheckCounts(
  slug: string,
  filters: CheckApiFilters,
  signal: AbortSignal,
): Promise<StateCounts> {
  const response = await serverClient.get<unknown>(
    operationPath(contract.countChecks.path, { slug }),
    {
      params: filters,
      signal,
    },
  )
  return stateCountsSchema.parse(response.data)
}

export async function fetchCheck(
  slug: string,
  id: string,
  signal: AbortSignal,
): Promise<CheckRecord> {
  const response = await serverClient.get<unknown>(
    operationPath(contract.getCheck.path, { slug, id }),
    { signal },
  )
  return checkSchema.parse(response.data)
}

export async function pauseCheck(slug: string, id: string): Promise<CheckRecord> {
  const response = await serverClient.post<unknown>(
    operationPath(contract.pauseCheck.path, { slug, id }),
    { reason: PausedReason.MANUAL },
  )
  return checkSchema.parse(response.data)
}

export async function resumeCheck(slug: string, id: string): Promise<CheckRecord> {
  const response = await serverClient.post<unknown>(
    operationPath(contract.resumeCheck.path, { slug, id }),
  )
  return checkSchema.parse(response.data)
}

export async function deleteCheck(slug: string, id: string): Promise<void> {
  await serverClient.delete(operationPath(contract.deleteCheck.path, { slug, id }))
}

export async function bulkChecks(
  slug: string,
  request: BulkChecksRequest,
): Promise<BulkChecksResult> {
  const response = await serverClient.post<unknown>(
    operationPath(contract.bulkChecks.path, { slug }),
    request,
  )
  return bulkChecksResponseSchema.parse(response.data)
}
