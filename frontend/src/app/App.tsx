import { AppRouter } from '@/app/router.tsx'
import { AppProviders } from '@/app/providers.tsx'

export function App() {
  return (
    <AppProviders>
      <AppRouter />
    </AppProviders>
  )
}
