import { Button, Text } from '@mantine/core'
import { modals } from '@mantine/modals'
import type { TFunction } from 'i18next'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { touchStyle } from '../../../shared/theme/mantine/styles'
import { TokensText } from '../translations'
import type { TokenRow } from '../types'

interface RevokeTokenButtonProps {
  token: TokenRow
  revoking: boolean
  onRevoke: (id: string) => void
}

function requestRevoke(t: TFunction, token: TokenRow, onRevoke: (id: string) => void): void {
  modals.openConfirmModal({
    title: t(TokensText.revoke.title),
    children: <Text size="sm">{t(TokensText.revoke.body, { name: token.name })}</Text>,
    labels: {
      confirm: t(TokensText.revoke.confirm),
      cancel: t('common.cancel'),
    },
    confirmProps: { color: 'danger' },
    onConfirm: () => {
      onRevoke(token.id)
    },
  })
}

export function RevokeTokenButton({
  token,
  revoking,
  onRevoke,
}: RevokeTokenButtonProps): ReactElement {
  const { t } = useTranslation()

  return (
    <Button
      variant="default"
      color="danger"
      style={touchStyle}
      loading={revoking}
      onClick={() => {
        requestRevoke(t, token, onRevoke)
      }}
    >
      {t(TokensText.revoke.confirm)}
    </Button>
  )
}
