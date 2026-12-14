import { Button } from '@mantine/core'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { touchStyle } from '../../../shared/theme/mantine/styles'

interface SessionLogoutButtonProps {
  id: string
  loading: boolean
  onEnd: (id: string) => void
}

export function SessionLogoutButton({
  id,
  loading,
  onEnd,
}: SessionLogoutButtonProps): ReactElement {
  const { t } = useTranslation()

  return (
    <Button
      variant="default"
      loading={loading}
      disabled={loading}
      style={touchStyle}
      onClick={() => {
        onEnd(id)
      }}
    >
      {t('sessions.logout')}
    </Button>
  )
}
