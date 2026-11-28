import { CheckState } from '../../../shared/api/generated/enums'
import { StatusState } from '../../../shared/ui'
import type { CheckDetailsData } from '../details/checkDetailsTypes'
import type { CheckRowData, FacetOption, StateFacets } from '../list/types'
import type { CheckRecord, StateCounts } from './checks.schemas'

const INTERVAL_SUFFIX = ' s'

// One lookup from the contract state to the badge state and the counter field:
// the list, the details and the facet counts all read the same map.
const STATE_COLOR = {
  [CheckState.UP]: StatusState.UP,
  [CheckState.DEGRADED]: StatusState.DEGRADED,
  [CheckState.DOWN]: StatusState.DOWN,
  [CheckState.UNKNOWN]: StatusState.UNKNOWN,
} as const satisfies Record<CheckState, StatusState>

const FACET_STATES: readonly CheckState[] = [
  CheckState.DOWN,
  CheckState.DEGRADED,
  CheckState.UP,
  CheckState.UNKNOWN,
]

export function toCheckRow(check: CheckRecord): CheckRowData {
  return {
    id: check.id,
    name: check.name,
    target: check.target,
    type: check.type,
    state: STATE_COLOR[check.state],
    lastResultAt: check.lastResult?.checkedAt ?? null,
    intervalSeconds: check.intervalSeconds,
    ...(check.groupName === undefined ? {} : { group: check.groupName }),
    tags: check.tags,
  }
}

export function toCheckDetails(check: CheckRecord): CheckDetailsData {
  return {
    name: check.name,
    target: check.target,
    state: STATE_COLOR[check.state],
    paused: check.paused,
    lastCheckedAt: check.lastResult?.checkedAt ?? check.updatedAt,
    facts: {
      interval: `${check.intervalSeconds.toString()}${INTERVAL_SUFFIX}`,
      timeout: `${check.timeoutSeconds.toString()}${INTERVAL_SUFFIX}`,
      type: check.type,
    },
  }
}

export function stateFacets(
  counts: StateCounts | undefined,
  label: (state: StatusState) => string,
): StateFacets {
  if (counts === undefined) {
    return []
  }
  const options: FacetOption<CheckState>[] = FACET_STATES.map((state) => ({
    value: state,
    label: label(STATE_COLOR[state]),
    count: counts[STATE_COLOR[state]],
  }))
  return options
}

export function totalFromCounts(counts: StateCounts | undefined): number | undefined {
  if (counts === undefined) {
    return undefined
  }
  return Object.values(counts).reduce((total, count) => total + count, 0)
}
