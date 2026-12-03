export const sessionsResources = {
  pl: {
    sessions: {
      summary_one: '1 urządzenie, na którym jesteś zalogowany',
      summary_few: '{{count}} urządzenia, na których jesteś zalogowany',
      summary_many: '{{count}} urządzeń, na których jesteś zalogowany',
      summary_other: '{{count}} urządzenia, na których jesteś zalogowany',
      columns: {
        createdAt: 'Zalogowano',
        lastUsedAt: 'Ostatnio aktywna',
        expiresAt: 'Wygasa',
        current: 'Bieżąca',
        action: 'Akcja',
      },
      current: 'to urządzenie',
      logout: 'Wyloguj',
      logoutOthers: 'Wyloguj inne urządzenia',
      confirmTitle: 'Wylogować inne urządzenia?',
      confirmBody_one:
        'Zakończysz 1 sesję. Bieżąca sesja zostaje aktywna. Tokeny API nie zostaną unieważnione.',
      confirmBody_few:
        'Zakończysz {{count}} sesje. Bieżąca sesja zostaje aktywna. Tokeny API nie zostaną unieważnione.',
      confirmBody_many:
        'Zakończysz {{count}} sesji. Bieżąca sesja zostaje aktywna. Tokeny API nie zostaną unieważnione.',
      confirmBody_other:
        'Zakończysz {{count}} sesji. Bieżąca sesja zostaje aktywna. Tokeny API nie zostaną unieważnione.',
      empty: 'Brak aktywnych sesji.',
      loading: 'Ładowanie sesji…',
      error: 'Nie udało się wczytać sesji.',
    },
  },
  en: {
    sessions: {
      summary_one: '1 device where you are signed in',
      summary_other: '{{count}} devices where you are signed in',
      columns: {
        createdAt: 'Signed in',
        lastUsedAt: 'Last active',
        expiresAt: 'Expires',
        current: 'Current',
        action: 'Action',
      },
      current: 'this device',
      logout: 'Log out',
      logoutOthers: 'Log out other devices',
      confirmTitle: 'Log out other devices?',
      confirmBody_one:
        'You will end 1 session. The current session stays active. API tokens will not be revoked.',
      confirmBody_other:
        'You will end {{count}} sessions. The current session stays active. API tokens will not be revoked.',
      empty: 'No active sessions.',
      loading: 'Loading sessions…',
      error: 'Could not load the sessions.',
    },
  },
} as const
