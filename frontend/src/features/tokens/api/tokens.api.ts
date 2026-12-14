import { contract } from '../../../shared/api/generated/contract'
import { serverClient } from '../../../shared/api/instances'
import { operationPath } from '../../../shared/api/operationPath'
import type { CreateTokenRequest } from '../../../shared/api/generated/types'
import type { CreatedTokenSecret, NewTokenValues, TokenRow } from '../types'
import { createTokenResponseSchema, toTokenRow, tokensPageSchema } from './tokens.schemas'

export async function listTokens(slug: string, signal: AbortSignal): Promise<TokenRow[]> {
  const url = operationPath(contract.listTokens.path, { slug })
  const response = await serverClient.get<unknown>(url, { signal })
  return tokensPageSchema.parse(response.data).items.map(toTokenRow)
}

export async function createToken(
  slug: string,
  values: NewTokenValues,
): Promise<CreatedTokenSecret> {
  const url = operationPath(contract.createToken.path, { slug })
  const body: CreateTokenRequest = {
    name: values.name,
    scope: values.scope,
    expiresAt: values.expiresAt,
  }
  const response = await serverClient.post<unknown>(url, body)
  const created = createTokenResponseSchema.parse(response.data)
  return { name: created.token.name, secret: created.secret }
}

export async function revokeToken(slug: string, id: string): Promise<void> {
  const url = operationPath(contract.revokeToken.path, { slug, id })
  await serverClient.delete(url)
}
