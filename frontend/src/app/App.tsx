import { MantineProvider } from '@mantine/core'
import { ModalsProvider } from '@mantine/modals'
import { QueryClientProvider } from '@tanstack/react-query'
import type { QueryClient } from '@tanstack/react-query'
import { RouterProvider } from '@tanstack/react-router'
import { useMemo } from 'react'
import type { ReactElement, ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { createAppTheme, uptimeExtension } from '../shared/theme'
import './i18n'
import type { AppRouter } from './router'

interface AppProps {
  router: AppRouter
  queryClient: QueryClient
}

interface AppThemeProviderProps {
  children: ReactNode
  env?: 'test'
}

export function AppThemeProvider({ children, env }: AppThemeProviderProps): ReactElement {
  const { t } = useTranslation()
  const appTheme = useMemo(
    () =>
      createAppTheme({
        extensions: [uptimeExtension],
        labels: { close: t('common.close') },
      }),
    [t],
  )
  return (
    <MantineProvider
      {...(env === undefined ? {} : { env })}
      theme={appTheme.theme}
      cssVariablesResolver={appTheme.cssVariablesResolver}
      defaultColorScheme="auto"
    >
      <ModalsProvider modalProps={{ centered: true }}>{children}</ModalsProvider>
    </MantineProvider>
  )
}

export default function App({ router, queryClient }: AppProps): ReactElement {
  return (
    <AppThemeProvider>
      <QueryClientProvider client={queryClient}>
        <RouterProvider router={router} />
      </QueryClientProvider>
    </AppThemeProvider>
  )
}
