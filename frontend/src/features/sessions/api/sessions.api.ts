import { contract } from '../../../shared/api/generated/contract'
import { serverClient } from '../../../shared/api/instances'
import { operationPath } from '../../../shared/api/operationPath'
import type { SessionRow } from '../types'
import { sessionSchema, toSessionRow } from './sessions.schemas'

export async function listMySessions(signal: AbortSignal): Promise<SessionRow[]> {
  const response = await serverClient.get<unknown>(contract.listMySessions.path, { signal })
  return sessionSchema.array().parse(response.data).map(toSessionRow)
}

export async function revokeMySession(id: string): Promise<void> {
  const url = operationPath(contract.revokeMySession.path, { id })
  await serverClient.delete(url)
}

export async function revokeMyOtherSessions(): Promise<void> {
  await serverClient.delete(contract.revokeMyOtherSessions.path)
}
