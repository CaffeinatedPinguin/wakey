export const TokensText = {
  title: 'tokens.title',
  newToken: 'tokens.newToken',
  columns: {
    name: 'tokens.columns.name',
    scope: 'tokens.columns.scope',
    expiry: 'tokens.columns.expiry',
    lastUsed: 'tokens.columns.lastUsed',
    state: 'tokens.columns.state',
    actions: 'tokens.columns.actions',
  },
  scope: {
    READ: 'tokens.scope.READ',
    WRITE: 'tokens.scope.WRITE',
  },
  state: {
    active: 'tokens.state.active',
    expired: 'tokens.state.expired',
    revoked: 'tokens.state.revoked',
  },
  expiryNever: 'tokens.expiry.never',
  lastUsedNever: 'tokens.lastUsed.never',
  form: {
    title: 'tokens.form.title',
    name: 'tokens.form.name',
    scope: 'tokens.form.scope',
    expiresAt: 'tokens.form.expiresAt',
    expiresHint: 'tokens.form.expiresHint',
    nameRequired: 'tokens.form.nameRequired',
    expiryPast: 'tokens.form.expiryPast',
    expiryInvalid: 'tokens.form.expiryInvalid',
    submit: 'tokens.form.submit',
  },
  secret: {
    title: 'tokens.secret.title',
    warning: 'tokens.secret.warning',
    copy: 'tokens.secret.copy',
    copied: 'tokens.secret.copied',
  },
  revoke: {
    title: 'tokens.revoke.title',
    body: 'tokens.revoke.body',
    confirm: 'tokens.revoke.confirm',
  },
  list: {
    loading: 'tokens.list.loading',
    error: 'tokens.list.error',
    empty: 'tokens.list.empty',
  },
} as const

export const tokensResources = {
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
      },
    },
  },
} as const
