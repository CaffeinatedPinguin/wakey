import { checkDetailsResources } from './details/translations'
import { checksListResources } from './list/translations'

const pageResources = {
  pl: {
    page: {
      bulkAffected_one: 'Zmieniono 1 check',
      bulkAffected_few: 'Zmieniono {{count}} checki',
      bulkAffected_many: 'Zmieniono {{count}} checków',
      bulkAffected_other: 'Zmieniono {{count}} checka',
      delete: {
        title: 'Usunąć checki?',
        body_one: 'Usunąć 1 check? Tej operacji nie można cofnąć.',
        body_few: 'Usunąć {{count}} checki? Tej operacji nie można cofnąć.',
        body_many: 'Usunąć {{count}} checków? Tej operacji nie można cofnąć.',
        body_other: 'Usunąć {{count}} checka? Tej operacji nie można cofnąć.',
        confirm: 'Usuń',
      },
    },
  },
  en: {
    page: {
      bulkAffected_one: 'Changed 1 check',
      bulkAffected_other: 'Changed {{count}} checks',
      delete: {
        title: 'Delete the checks?',
        body_one: 'Delete 1 check? This action cannot be undone.',
        body_other: 'Delete {{count}} checks? This action cannot be undone.',
        confirm: 'Delete',
      },
    },
  },
} as const

// The view modules own distinct `checks.*` subtrees, so the feature bundle is
// composed from named keys rather than merged by spreading whole objects.
export const resources = {
  pl: {
    checks: {
      list: checksListResources.pl.checks.list,
      details: checkDetailsResources.pl.checks.details,
      ...pageResources.pl,
    },
  },
  en: {
    checks: {
      list: checksListResources.en.checks.list,
      details: checkDetailsResources.en.checks.details,
      ...pageResources.en,
    },
  },
} as const
