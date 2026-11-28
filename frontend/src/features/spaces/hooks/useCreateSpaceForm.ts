import { useForm } from '@mantine/form'
import type { UseFormReturnType } from '@mantine/form'
import type { TFunction } from 'i18next'
import type { ChangeEvent, Dispatch, SetStateAction } from 'react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { applyApiException } from '../../../shared/api/formErrors'
import {
  CREATE_SPACE_REQUEST_NAME_MAX_LENGTH,
  CREATE_SPACE_REQUEST_SLUG_MAX_LENGTH,
  CREATE_SPACE_REQUEST_SLUG_MIN_LENGTH,
} from '../../../shared/api/generated/limits'
import type { CreateSpaceRequest } from '../../../shared/api/generated/types'
import { useCreateSpace } from '../api/spaces.queries'
import { isValidSlug, slugFromName } from '../slug'

export interface UseCreateSpaceFormOptions {
  onClose: () => void
  onCreated: (slug: string) => void
}

export interface CreateSpaceForm {
  form: UseFormReturnType<CreateSpaceRequest>
  formError: string | null
  isPending: boolean
  close: () => void
  submit: (values: CreateSpaceRequest) => void
  onNameChange: (event: ChangeEvent<HTMLInputElement>) => void
  onSlugChange: (event: ChangeEvent<HTMLInputElement>) => void
}

type CreateSpaceMutation = ReturnType<typeof useCreateSpace>
type BooleanSetter = Dispatch<SetStateAction<boolean>>
type ErrorSetter = Dispatch<SetStateAction<string | null>>

interface SubmitArgs {
  values: CreateSpaceRequest
  create: CreateSpaceMutation
  form: UseFormReturnType<CreateSpaceRequest>
  close: () => void
  onCreated: (slug: string) => void
  setFormError: ErrorSetter
  t: TFunction
}

interface CloseArgs {
  create: CreateSpaceMutation
  form: UseFormReturnType<CreateSpaceRequest>
  setSlugEdited: BooleanSetter
  setFormError: ErrorSetter
  onClose: () => void
}

interface ChangeArgs {
  form: UseFormReturnType<CreateSpaceRequest>
  slugEdited: boolean
  setSlugEdited: BooleanSetter
}

function validateSpace(values: CreateSpaceRequest, t: TFunction): Record<string, string> {
  const errors: Record<string, string> = {}
  const name = values.name.trim()
  const nameLength = Array.from(name).length
  if (nameLength === 0) {
    errors.name = t('spaces.create.errors.nameRequired')
  }
  if (nameLength > CREATE_SPACE_REQUEST_NAME_MAX_LENGTH) {
    errors.name = t('errors.invalid_name', { max: CREATE_SPACE_REQUEST_NAME_MAX_LENGTH })
  }
  if (!isValidSlug(values.slug)) {
    errors.slug = t('errors.invalid_slug', {
      min: CREATE_SPACE_REQUEST_SLUG_MIN_LENGTH,
      max: CREATE_SPACE_REQUEST_SLUG_MAX_LENGTH,
    })
  }
  return errors
}

function closeForm({ create, form, setSlugEdited, setFormError, onClose }: CloseArgs): void {
  create.reset()
  form.reset()
  setSlugEdited(false)
  setFormError(null)
  onClose()
}

function submitForm({ values, create, form, close, onCreated, setFormError, t }: SubmitArgs): void {
  setFormError(null)
  create.mutate(
    { name: values.name.trim(), slug: values.slug },
    {
      onSuccess: (space) => {
        close()
        onCreated(space.slug)
      },
      onError: (error) => {
        setFormError(applyApiException(form, error, t))
      },
    },
  )
}

function nameChange(event: ChangeEvent<HTMLInputElement>, args: ChangeArgs): void {
  const value = event.currentTarget.value
  args.form.setFieldValue('name', value)
  if (!args.slugEdited) {
    args.form.setFieldValue('slug', slugFromName(value))
  }
}

function slugChange(event: ChangeEvent<HTMLInputElement>, args: ChangeArgs): void {
  args.setSlugEdited(true)
  args.form.setFieldValue('slug', event.currentTarget.value)
}

export function useCreateSpaceForm({
  onClose,
  onCreated,
}: UseCreateSpaceFormOptions): CreateSpaceForm {
  const { t } = useTranslation()
  const create = useCreateSpace()
  const [slugEdited, setSlugEdited] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const form = useForm<CreateSpaceRequest>({
    initialValues: { name: '', slug: '' },
    validate: (values) => validateSpace(values, t),
  })
  const close = (): void => {
    closeForm({ create, form, setSlugEdited, setFormError, onClose })
  }

  return {
    form,
    formError,
    isPending: create.isPending,
    close,
    submit: (values) => {
      submitForm({ values, create, form, close, onCreated, setFormError, t })
    },
    onNameChange: (event) => {
      nameChange(event, { form, slugEdited, setSlugEdited })
    },
    onSlugChange: (event) => {
      slugChange(event, { form, slugEdited, setSlugEdited })
    },
  }
}
