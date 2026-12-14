import type { ReactElement } from 'react'
import { TokenState, tokenState } from '../model'
import type { TokenRow } from '../types'
import { RevokeTokenButton } from './RevokeTokenButton'

interface TokenRevokeActionProps {
  token: TokenRow
  now: Date
  revokingId: string | null
  onRevoke: (id: string) => void
}

export function TokenRevokeAction(props: TokenRevokeActionProps): ReactElement | null {
  if (tokenState(props.token, props.now) !== TokenState.ACTIVE) {
    return null
  }

  return (
    <RevokeTokenButton
      token={props.token}
      revoking={props.revokingId === props.token.id}
      onRevoke={props.onRevoke}
    />
  )
}
