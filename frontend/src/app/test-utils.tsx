import type { PropsWithChildren, ReactElement } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { WorkstationProvider } from '@/lib/hooks/useWorkstation.tsx'

interface RenderWithAppOptions {
  route?: string
}

export function renderWithApp(
  ui: ReactElement,
  options?: RenderWithAppOptions,
) {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: {
        retry: false,
      },
      mutations: {
        retry: false,
      },
    },
  })

  function Wrapper({ children }: PropsWithChildren) {
    return (
      <MemoryRouter initialEntries={[options?.route ?? '/']}>
        <QueryClientProvider client={queryClient}>
          <WorkstationProvider>{children}</WorkstationProvider>
        </QueryClientProvider>
      </MemoryRouter>
    )
  }

  return render(ui, { wrapper: Wrapper })
}
