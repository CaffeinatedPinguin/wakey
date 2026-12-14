import type { TFunction } from 'i18next'
import type { ReactElement } from 'react'
import { useEffect, useRef } from 'react'
import { useTranslation } from 'react-i18next'
import { useQueryClient } from '@tanstack/react-query'
import { SpaceRole } from '../../../shared/api/generated/enums'
import { apiErrorMessage } from '../../../shared/api/formErrors'
import { tokensQueryKeys, useCreateToken, useRevokeToken, useTokens } from '../api/tokens.queries'
import { TokensStatus } from '../types'
import type { ApiTokensViewProps, NewTokenValues } from '../types'
import { ApiTokensView } from './ApiTokensView'
import { TokensMissingSpace } from './TokenStates'

export interface ApiTokensTabProps {
  spaceSlug: string | undefined
  role: SpaceRole | null
  isAdmin: boolean
}

interface TokensContentProps {
  spaceSlug: string
  role: SpaceRole | null
  isAdmin: boolean
}

function listStatus(isPending: boolean, isError: boolean): TokensStatus {
  if (isPending) {
    return TokensStatus.LOADING
  }
  return isError ? TokensStatus.ERROR : TokensStatus.READY
}

function errorText(t: TFunction, error: Error | null): string | null {
  return error === null ? null : apiErrorMessage(t, error)
}

function ApiTokensContent(props: TokensContentProps): ReactElement {
  const { t } = useTranslation()
  const tokens = useTokens(props.spaceSlug)
  const create = useCreateToken(props.spaceSlug)
  const revoke = useRevokeToken(props.spaceSlug)
  const queryClient = useQueryClient()
  const resetCreate = create.reset
  const previousSpace = useRef(props.spaceSlug)
  const canWrite = props.isAdmin || props.role === SpaceRole.EDITOR
  const rows = tokens.data ?? []

  // A secret belongs to one space; leaving that space removes it from memory.
  useEffect(() => {
    if (previousSpace.current !== props.spaceSlug) {
      previousSpace.current = props.spaceSlug
      resetCreate()
    }
  }, [props.spaceSlug, resetCreate])

  const createToken = (values: NewTokenValues): void => {
    create.mutate(values)
  }

  const view: ApiTokensViewProps = {
    status: listStatus(tokens.isPending, tokens.isError),
    tokens: rows,
    canWrite,
    createdSecret: create.data ?? null,
    create: { creating: create.isPending, error: errorText(t, create.error) },
    revoke: {
      revokingId: revoke.isPending ? revoke.variables : null,
      error: errorText(t, revoke.error),
    },
    actions: {
      onCreate: createToken,
      onDismissSecret: () => {
        create.reset()
      },
      onRevoke: (id) => {
        revoke.mutate(id)
      },
      onRetry: () => {
        void queryClient.invalidateQueries({ queryKey: tokensQueryKeys.space(props.spaceSlug) })
      },
    },
  }

  return <ApiTokensView {...view} />
}

export function ApiTokensTab(props: ApiTokensTabProps): ReactElement {
  if (props.spaceSlug === undefined) {
    return <TokensMissingSpace />
  }
  return <ApiTokensContent spaceSlug={props.spaceSlug} role={props.role} isAdmin={props.isAdmin} />
}
