import { useNavigate, useParams, useSearch } from '@tanstack/react-router'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { isNotFoundException } from '../../shared/api/client'
import { BulkCheckAction } from '../../shared/api/generated/enums'
import { toCheckDetails } from './api/checks.adapters'
import { useCheck } from './api/checks.queries'
import { CheckDetailsView } from './details/CheckDetailsView'
import { CheckDetailsMissingSpace } from './details/CheckDetailsStates'
import { useCheckActionMutation } from './useCheckActions'

interface CheckDetailsContentProps {
  space: string
  checkId: string
}

function CheckDetailsContent({ space, checkId }: CheckDetailsContentProps): ReactElement {
  const { i18n } = useTranslation()
  const query = useCheck(space, checkId)
  const mutation = useCheckActionMutation(space)
  const navigate = useNavigate()
  const data = query.data === undefined ? null : toCheckDetails(query.data, i18n.language)
  const notFound = query.status === 'error' && isNotFoundException(query.error)

  function runAction(action: BulkCheckAction): void {
    mutation.mutate(
      { action, id: checkId },
      {
        onSuccess: () => {
          if (action === BulkCheckAction.DELETE) {
            void navigate({ to: '/checks', search: (previous) => previous })
          }
        },
      },
    )
  }

  return (
    <CheckDetailsView
      data={data}
      status={query.status}
      notFound={notFound}
      onAction={runAction}
      busy={mutation.isPending}
      onRetry={() => {
        void query.refetch()
      }}
      now={new Date()}
    />
  )
}

export function CheckDetailsPage(): ReactElement {
  const { checkId } = useParams({ from: '/panel/checks/$checkId' })
  const { space } = useSearch({ from: '/panel/checks/$checkId' })
  if (space === undefined) {
    return <CheckDetailsMissingSpace />
  }
  return <CheckDetailsContent space={space} checkId={checkId} />
}
