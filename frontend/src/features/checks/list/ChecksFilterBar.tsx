import { Button, Drawer, Group, Radio, Stack, Text, TextInput } from '@mantine/core'
import { useDisclosure } from '@mantine/hooks'
import { IconFilter } from '@tabler/icons-react'
import type { ReactElement } from 'react'
import { useTranslation } from 'react-i18next'
import { useIsMobile } from '../../../shared/ui'
import { sheetStyles, touchStyle } from '../../../shared/theme/mantine/styles'
import { checkStateSchema } from '../api/checks.schemas'
import type { ListFilters, StateFacets } from './types'

interface FilterControlsProps {
  filters: ListFilters
  facets: StateFacets
  onFiltersChange: (filters: ListFilters) => void
}

interface ChecksFilterBarProps extends FilterControlsProps {
  totalCount: number
}

function withoutState(filters: ListFilters): ListFilters {
  const next = { ...filters }
  delete next.state
  return next
}

// The server accepts one state, so the facet is a radio group: a second choice
// replaces the first and clicking the selected option again clears the filter.
function FacetGroup({ filters, facets, onFiltersChange }: FilterControlsProps): ReactElement {
  const { t } = useTranslation()

  return (
    <Stack gap="xs">
      <Text size="xs" fw={600} tt="uppercase" c="dimmed">
        {t('checks.list.facets.state')}
      </Text>
      <Radio.Group
        value={filters.state ?? ''}
        onChange={(value) => {
          const parsed = checkStateSchema.safeParse(value)
          const next = parsed.success ? { ...filters, state: parsed.data } : withoutState(filters)
          onFiltersChange(next)
        }}
      >
        <Stack gap="xs">
          {facets.map((option) => (
            <Group key={option.value} justify="space-between" wrap="nowrap">
              <Radio
                value={option.value}
                label={option.label}
                onClick={() => {
                  if (filters.state === option.value) {
                    onFiltersChange(withoutState(filters))
                  }
                }}
              />
              <Text size="xs" c="dimmed">
                {option.count}
              </Text>
            </Group>
          ))}
        </Stack>
      </Radio.Group>
    </Stack>
  )
}

function FilterControls({ filters, facets, onFiltersChange }: FilterControlsProps): ReactElement {
  const { t } = useTranslation()

  return (
    <Stack gap="md">
      <TextInput
        label={t('checks.list.filters.search')}
        placeholder={t('checks.list.filters.searchPlaceholder')}
        value={filters.q ?? ''}
        onChange={(event) => {
          onFiltersChange({ ...filters, q: event.currentTarget.value })
        }}
      />
      {facets.length === 0 ? null : (
        <FacetGroup filters={filters} facets={facets} onFiltersChange={onFiltersChange} />
      )}
    </Stack>
  )
}

function MobileFilterSheet(props: ChecksFilterBarProps): ReactElement {
  const { t } = useTranslation()
  const [opened, { open, close }] = useDisclosure(false)

  return (
    <>
      <Button
        variant="default"
        leftSection={<IconFilter size="var(--app-size-icon)" />}
        style={touchStyle}
        onClick={open}
      >
        {t('checks.list.filters.trigger')}
      </Button>
      <Drawer
        opened={opened}
        onClose={close}
        position="bottom"
        size="auto"
        title={t('checks.list.filters.title')}
        styles={sheetStyles}
      >
        <Stack gap="md">
          <FilterControls
            filters={props.filters}
            facets={props.facets}
            onFiltersChange={props.onFiltersChange}
          />
          <Button fullWidth style={touchStyle} onClick={close}>
            {t('checks.list.filters.apply', { count: props.totalCount })}
          </Button>
        </Stack>
      </Drawer>
    </>
  )
}

export function ChecksFilterBar(props: ChecksFilterBarProps): ReactElement {
  const isMobile = useIsMobile()

  if (!isMobile) {
    return (
      <FilterControls
        filters={props.filters}
        facets={props.facets}
        onFiltersChange={props.onFiltersChange}
      />
    )
  }
  return <MobileFilterSheet {...props} />
}
