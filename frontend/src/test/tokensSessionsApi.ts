import { appConfig } from '../shared/config'
import { ErrorCode, TokenScope } from '../shared/api/generated/enums'
import type { SpaceRole } from '../shared/api/generated/enums'
import { signedInUser } from './data'
import { installMockApi } from './mockApi'
import type { MockReply, MockRequest } from './mockApi'

const BASE = appConfig.apiBaseUrl

export const SECRET = 'wk_test_secret'
export const TOKEN_ID = 'token-1'
export const OTHER_SESSION_ID = 's2'

export interface TokenFixture {
  id: string
  name: string
  scope: TokenScope
  createdAt: string
  lastUsedAt?: string
  revokedAt?: string
}

export interface SessionFixture {
  id: string
  createdAt: string
  lastUsedAt: string
  expiresAt: string
  current: boolean
}

export interface ApiState {
  me: typeof signedInUser
  role: SpaceRole | null
  spaces: string[]
  tokens: Record<string, TokenFixture[]>
  tokenFetches: Record<string, number>
  sessions: SessionFixture[]
  sessionFetches: number
  revokedTokenIds: string[]
  revokedSessionIds: string[]
  otherSessionsRevoked: boolean
  createFails: boolean
}

function createState(): ApiState {
  return {
    me: { ...signedInUser },
    role: 'EDITOR',
    spaces: ['alpha', 'beta'],
    tokens: {
      alpha: [
        {
          id: TOKEN_ID,
          name: 'ci-deploy',
          scope: TokenScope.WRITE,
          createdAt: '2026-12-01T09:00:00.000Z',
        },
      ],
      beta: [
        {
          id: 'token-beta',
          name: 'beta-token',
          scope: TokenScope.READ,
          createdAt: '2026-12-02T09:00:00.000Z',
        },
      ],
    },
    tokenFetches: { alpha: 0, beta: 0 },
    sessions: [
      {
        id: 's1',
        createdAt: '2026-12-01T08:00:00.000Z',
        lastUsedAt: '2026-12-03T11:55:00.000Z',
        expiresAt: '2026-12-04T11:55:00.000Z',
        current: true,
      },
      {
        id: OTHER_SESSION_ID,
        createdAt: '2026-12-02T21:10:00.000Z',
        lastUsedAt: '2026-12-03T09:00:00.000Z',
        expiresAt: '2026-12-04T09:00:00.000Z',
        current: false,
      },
    ],
    sessionFetches: 0,
    revokedTokenIds: [],
    revokedSessionIds: [],
    otherSessionsRevoked: false,
    createFails: false,
  }
}

function space(state: ApiState, slug: string): object {
  return { slug, name: slug.toUpperCase(), role: state.role, version: 1 }
}

function tokensUrl(slug: string): string {
  return `${BASE}/spaces/${slug}/tokens`
}

function createdToken(body: string): TokenFixture {
  const parsed = JSON.parse(body) as { name: string; scope: TokenScope }
  return {
    id: 'token-new',
    name: parsed.name,
    scope: parsed.scope,
    createdAt: '2026-12-03T12:00:00.000Z',
  }
}

function createTokenReply(state: ApiState, slug: string, body: string): MockReply {
  if (state.createFails) {
    return {
      status: 400,
      data: { code: ErrorCode.INVALID_NAME, params: { max: 100 }, errors: [] },
    }
  }
  const token = createdToken(body)
  state.tokens[slug] = [token, ...(state.tokens[slug] ?? [])]
  return { status: 201, data: { secret: SECRET, token } }
}

function revokeTokenReply(state: ApiState, slug: string, url: string): MockReply {
  const id = url.slice(tokensUrl(slug).length + 1)
  state.revokedTokenIds.push(id)
  state.tokens[slug] = (state.tokens[slug] ?? []).map((token) =>
    token.id === id ? { ...token, revokedAt: '2026-12-03T12:00:00.000Z' } : token,
  )
  return { status: 204 }
}

function directReply(state: ApiState, url: string): MockReply | undefined {
  if (url === `${BASE}/me`) {
    return { status: 200, data: state.me }
  }
  if (url === `${BASE}/spaces`) {
    return {
      status: 200,
      data: { items: state.spaces.map((slug) => space(state, slug)), nextCursor: null },
    }
  }
  const spacePrefix = `${BASE}/spaces/`
  if (state.spaces.some((slug) => url === `${spacePrefix}${slug}`)) {
    return { status: 200, data: space(state, url.slice(spacePrefix.length)) }
  }
  return undefined
}

function eraseSessions(state: ApiState, request: MockRequest): MockReply {
  const url = request.url.split('?')[0] ?? ''
  if (url === `${BASE}/me/sessions`) {
    state.otherSessionsRevoked = true
    state.sessions = state.sessions.filter((session) => session.current)
    return { status: 204 }
  }
  const prefix = `${BASE}/me/sessions/`
  const id = url.slice(prefix.length)
  state.revokedSessionIds.push(id)
  state.sessions = state.sessions.filter((session) => session.id !== id)
  return { status: 204 }
}

function sessionReply(
  state: ApiState,
  request: MockRequest,
  url: string,
  method: string,
): MockReply | undefined {
  if (url !== `${BASE}/me/sessions` && !url.startsWith(`${BASE}/me/sessions/`)) {
    return undefined
  }
  if (method === 'get') {
    state.sessionFetches += 1
    return { status: 200, data: state.sessions }
  }
  return eraseSessions(state, request)
}

function tokenReply(
  state: ApiState,
  request: MockRequest,
  url: string,
  method: string,
): MockReply | undefined {
  for (const slug of ['alpha', 'beta']) {
    const tokenUrl = tokensUrl(slug)
    if (url === tokenUrl && method === 'get') {
      state.tokenFetches[slug] = (state.tokenFetches[slug] ?? 0) + 1
      return { status: 200, data: { items: state.tokens[slug] ?? [], nextCursor: null } }
    }
    if (url === tokenUrl && method === 'post') {
      return createTokenReply(state, slug, request.body)
    }
    if (url.startsWith(`${tokenUrl}/`) && method === 'delete') {
      return revokeTokenReply(state, slug, url)
    }
  }
  return undefined
}

function handleRequest(state: ApiState, request: MockRequest): MockReply {
  const url = request.url.split('?')[0] ?? ''
  const method = request.method.toLowerCase()
  return (
    directReply(state, url) ??
    sessionReply(state, request, url, method) ??
    tokenReply(state, request, url, method) ?? { status: 404, data: { code: ErrorCode.NOT_FOUND } }
  )
}

export function installTokenSessionsApi(): ApiState {
  const state = createState()
  installMockApi((request) => handleRequest(state, request))
  return state
}
