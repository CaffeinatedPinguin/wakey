import type { UseFormReturnType } from '@mantine/form'
import { useForm } from '@mantine/form'
import {
  Alert,
  Button,
  Group,
  Input,
  Modal,
  SegmentedControl,
  Stack,
  TextInput,
} from '@mantine/core'
import type { TFunction } from 'i18next'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { touchStyle } from '../../../shared/theme/mantine/styles'
import { toNewTokenValues, validateTokenForm } from '../model'
import type { TokenFormValues } from '../model'
import { TokenScope } from '../types'
import type { NewTokenValues } from '../types'

interface NewTokenDialogProps {
  opened: boolean
  canWrite: boolean
  creating: boolean
  error: string | null
  onClose: () => void
  onCreate: (values: NewTokenValues) => void
}

interface TokenFormFieldsProps {
  form: UseFormReturnType<TokenFormValues>
  canWrite: boolean
}

interface TokenDialogActionsProps {
  creating: boolean
  onClose: () => void
}

function scopeOptions(canWrite: boolean, t: TFunction): { value: string; label: string }[] {
  const read = { value: TokenScope.READ, label: t('tokens.scope.READ') }
  if (!canWrite) {
    return [read]
  }
  return [read, { value: TokenScope.WRITE, label: t('tokens.scope.WRITE') }]
}

function TokenFormFields({ form, canWrite }: TokenFormFieldsProps): ReactElement {
  const { t } = useTranslation()

  return (
    <>
      <TextInput label={t('tokens.form.name')} {...form.getInputProps('name')} />
      <Input.Wrapper label={t('tokens.form.scope')}>
        <SegmentedControl
          fullWidth
          data={scopeOptions(canWrite, t)}
          value={form.values.scope}
          onChange={(value) => {
            form.setFieldValue(
              'scope',
              value === TokenScope.WRITE ? TokenScope.WRITE : TokenScope.READ,
            )
          }}
        />
      </Input.Wrapper>
      <TextInput
        type="date"
        label={t('tokens.form.expiresAt')}
        description={t('tokens.form.expiresHint')}
        {...form.getInputProps('expiryDate')}
      />
    </>
  )
}

function TokenDialogActions({ creating, onClose }: TokenDialogActionsProps): ReactElement {
  const { t } = useTranslation()

  return (
    <Group justify="flex-end">
      <Button
        variant="default"
        type="reset"
        style={touchStyle}
        disabled={creating}
        onClick={onClose}
      >
        {t('common.cancel')}
      </Button>
      <Button type="submit" style={touchStyle} loading={creating}>
        {t('tokens.form.submit')}
      </Button>
    </Group>
  )
}

export function NewTokenDialog(props: NewTokenDialogProps): ReactElement {
  const { t } = useTranslation()
  const form = useForm<TokenFormValues>({
    initialValues: { name: '', scope: TokenScope.READ, expiryDate: '' },
    validate: (values) => validateTokenForm(values, t),
  })

  // The values stay while the dialog is open, so a failed request keeps them.
  const submit = (values: TokenFormValues): void => {
    const payload = toNewTokenValues(values)
    if (payload === null) {
      return
    }
    props.onCreate(payload)
  }

  return (
    <Modal opened={props.opened} onClose={props.onClose} title={t('tokens.form.title')}>
      <form onSubmit={form.onSubmit(submit)} onReset={props.onClose}>
        <Stack gap="md">
          {props.error === null ? null : <Alert color="danger">{props.error}</Alert>}
          <TokenFormFields form={form} canWrite={props.canWrite} />
          <TokenDialogActions creating={props.creating} onClose={props.onClose} />
        </Stack>
      </form>
    </Modal>
  )
}
