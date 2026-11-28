import { describe, expect, it } from 'vitest'
import {
  CheckState,
  CheckType,
  ErrorCategory,
  PausedReason,
  SettingSource,
} from '../../../shared/api/generated/enums'
import { settingSourceSchema } from '../../settings/api/settings.schemas'
import {
  checkSchema,
  checkStateSchema,
  checkTypeSchema,
  errorCategorySchema,
  pausedReasonSchema,
} from './checks.schemas'

interface ClosedSetSchema {
  options: readonly string[]
  safeParse: (value: unknown) => { success: boolean }
}

function expectExactContractValues(schema: ClosedSetSchema, values: readonly string[]): void {
  expect([...schema.options].sort()).toEqual([...values].sort())
  for (const value of values) {
    expect(schema.safeParse(value).success).toBe(true)
  }
  expect(schema.safeParse('not_a_contract_value').success).toBe(false)
}

describe('closed sets of the client', () => {
  it('every closed set of the client is derived from the contract', () => {
    // given the closed sets generated from the API contract
    // when the schemas validate their values
    // then each schema accepts exactly the contract values and nothing else
    expectExactContractValues(checkStateSchema, Object.values(CheckState))
    expectExactContractValues(checkTypeSchema, Object.values(CheckType))
    expectExactContractValues(pausedReasonSchema, Object.values(PausedReason))
    expectExactContractValues(errorCategorySchema, Object.values(ErrorCategory))
    expectExactContractValues(settingSourceSchema, Object.values(SettingSource))
  })
})

describe('check schema', () => {
  const baseCheck = {
    id: 'c1',
    name: 'API',
    type: CheckType.HTTP,
    target: 'https://example.test/health',
    intervalSeconds: 60,
    timeoutSeconds: 10,
    retries: 1,
    paused: false,
    tags: [],
    state: CheckState.UP,
    needsConfigurationReview: false,
    version: 1,
    createdAt: '2026-11-20T10:00:00Z',
    updatedAt: '2026-11-20T10:00:00Z',
  }

  it('the configuration review flag is required and boolean', () => {
    // given a check as the server always sends it
    // when the flag is missing or has another type
    const withoutFlag: Record<string, unknown> = { ...baseCheck }
    delete withoutFlag.needsConfigurationReview

    // then only the complete, boolean check is accepted
    expect(checkSchema.safeParse(baseCheck).success).toBe(true)
    expect(checkSchema.safeParse(withoutFlag).success).toBe(false)
    expect(checkSchema.safeParse({ ...baseCheck, needsConfigurationReview: 'yes' }).success).toBe(
      false,
    )
  })
})
