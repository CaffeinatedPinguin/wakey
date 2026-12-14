export const resources = {
  pl: {
    tokens: {
      title: 'Tokeny API',
      newToken: 'Nowy token',
      columns: {
        name: 'Nazwa',
        scope: 'Zakres',
        expiry: 'Ważność',
        lastUsed: 'Ostatnio użyty',
        state: 'Stan',
        actions: 'Akcje',
      },
      scope: {
        READ: 'Odczyt',
        WRITE: 'Odczyt i zapis',
      },
      state: {
        active: 'Aktywny',
        expired: 'Wygasł',
        revoked: 'Unieważniony',
      },
      expiry: {
        never: 'Bez terminu',
      },
      lastUsed: {
        never: 'Nigdy',
      },
      form: {
        title: 'Nowy token',
        name: 'Nazwa',
        scope: 'Zakres',
        expiresAt: 'Data ważności',
        expiresHint: 'Puste pole oznacza token bez terminu ważności.',
        nameRequired: 'Podaj nazwę tokenu.',
        expiryPast: 'Data ważności musi być w przyszłości.',
        expiryInvalid: 'Podaj prawidłową datę.',
        submit: 'Utwórz',
      },
      secret: {
        title: 'Token „{{name}}” utworzony',
        warning: 'Skopiuj go teraz. Nie pokażemy go ponownie.',
        copy: 'Kopiuj',
        copied: 'Skopiowano',
      },
      revoke: {
        title: 'Unieważnić token?',
        body: 'Token „{{name}}” przestanie działać. Tej operacji nie można cofnąć.',
        confirm: 'Unieważnij',
      },
      list: {
        loading: 'Ładowanie tokenów…',
        error: 'Nie udało się wczytać tokenów.',
        empty: 'Nie masz jeszcze tokenów API.',
        missingSpace: 'Wybierz przestrzeń, żeby zobaczyć jej tokeny API.',
      },
    },
  },
  en: {
    tokens: {
      title: 'API tokens',
      newToken: 'New token',
      columns: {
        name: 'Name',
        scope: 'Scope',
        expiry: 'Expiry',
        lastUsed: 'Last used',
        state: 'State',
        actions: 'Actions',
      },
      scope: {
        READ: 'Read',
        WRITE: 'Read and write',
      },
      state: {
        active: 'Active',
        expired: 'Expired',
        revoked: 'Revoked',
      },
      expiry: {
        never: 'No expiry',
      },
      lastUsed: {
        never: 'Never',
      },
      form: {
        title: 'New token',
        name: 'Name',
        scope: 'Scope',
        expiresAt: 'Expiry date',
        expiresHint: 'Leave empty for a token without an expiry date.',
        nameRequired: 'Enter the token name.',
        expiryPast: 'The expiry date must be in the future.',
        expiryInvalid: 'Enter a valid date.',
        submit: 'Create',
      },
      secret: {
        title: 'Token “{{name}}” created',
        warning: 'Copy it now. We will not show it again.',
        copy: 'Copy',
        copied: 'Copied',
      },
      revoke: {
        title: 'Revoke the token?',
        body: 'The token “{{name}}” will stop working. This action cannot be undone.',
        confirm: 'Revoke',
      },
      list: {
        loading: 'Loading API tokens…',
        error: 'Could not load the API tokens.',
        empty: 'You have no API tokens yet.',
        missingSpace: 'Select a space to see its API tokens.',
      },
    },
  },
} as const
