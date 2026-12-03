import type { UseFormReturnType } from '@mantine/form'
import { useForm } from '@mantine/form'
import { Button, Group, Input, Modal, SegmentedControl, Stack, TextInput } from '@mantine/core'
import type { TFunction } from 'i18next'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { toNewTokenValues, validateTokenForm } from '../model'
import type { TokenFormValues } from '../model'
import { TokensText } from '../translations'
import { TokenScope } from '../types'
import type { NewTokenValues } from '../types'

interface NewTokenDialogProps {
  opened: boolean
  canWrite: boolean
  creating: boolean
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
  const read = { value: TokenScope.READ, label: t(TokensText.scope.READ) }
  if (!canWrite) {
    return [read]
  }
  return [read, { value: TokenScope.WRITE, label: t(TokensText.scope.WRITE) }]
}

function TokenFormFields({ form, canWrite }: TokenFormFieldsProps): ReactElement {
  const { t } = useTranslation()

  return (
    <>
      <TextInput label={t(TokensText.form.name)} {...form.getInputProps('name')} />
      <Input.Wrapper label={t(TokensText.form.scope)}>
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
        label={t(TokensText.form.expiresAt)}
        description={t(TokensText.form.expiresHint)}
        {...form.getInputProps('expiryDate')}
      />
    </>
  )
}

function TokenDialogActions({ creating, onClose }: TokenDialogActionsProps): ReactElement {
  const { t } = useTranslation()

  return (
    <Group justify="flex-end">
      <Button variant="default" type="reset" disabled={creating} onClick={onClose}>
        {t('common.cancel')}
      </Button>
      <Button type="submit" loading={creating}>
        {t(TokensText.form.submit)}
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

  const submit = (values: TokenFormValues): void => {
    const payload = toNewTokenValues(values)
    if (payload === null) {
      return
    }
    props.onCreate(payload)
    props.onClose()
  }

  return (
    <Modal opened={props.opened} onClose={props.onClose} title={t(TokensText.form.title)}>
      <form onSubmit={form.onSubmit(submit)} onReset={props.onClose}>
        <Stack gap="md">
          <TokenFormFields form={form} canWrite={props.canWrite} />
          <TokenDialogActions creating={props.creating} onClose={props.onClose} />
        </Stack>
      </form>
    </Modal>
  )
}
