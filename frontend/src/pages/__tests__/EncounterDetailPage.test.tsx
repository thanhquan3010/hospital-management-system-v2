import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router-dom'
import { renderWithApp } from '@/app/test-utils.tsx'
import EncounterDetailPage from '@/pages/EncounterDetailPage.tsx'

const encounterResponse = {
  id: 'enc-1',
  patientId: 'pat-1',
  patientName: 'Nguyen Thi A',
  patientHospitalNumber: 'HN-100',
  state: 'REGISTERED',
  archetype: 'EMERGENCY_VISIT',
  departmentId: 'dep_er',
  responsibleRole: 'RECEPTIONIST',
  operationalMode: 'NORMAL',
  updatedAt: '2026-03-08T23:12:00Z',
  version: 1,
  openedAt: '2026-03-08T23:10:00Z',
  reason: 'ER intake',
  timeline: [
    {
      id: 'evt-1',
      label: 'Encounter opened',
      description: 'Reception created the intake record.',
      eventType: 'EncounterOpened',
      at: '2026-03-08T23:10:00Z',
      actorRole: 'RECEPTIONIST',
    },
  ],
}

describe('EncounterDetailPage', () => {
  beforeEach(() => {
    class MockEventSource {
      onopen: (() => void) | null = null
      onmessage: ((event: MessageEvent<string>) => void) | null = null
      onerror: (() => void) | null = null

      constructor() {}

      close() {}
    }

    vi.stubGlobal('EventSource', MockEventSource)

    vi.spyOn(globalThis, 'fetch').mockImplementation(
      async (input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input)

        if (url.includes('/encounters/enc-1') && (init?.method ?? 'GET') === 'GET') {
          return new Response(JSON.stringify(encounterResponse))
        }

        if (url.endsWith('/encounters/enc-1/check-in') && init?.method === 'POST') {
          return new Response(
            JSON.stringify({
              encounterId: 'enc-1',
              outcome: 'APPLIED',
              auditReference: 'aud-2',
            }),
          )
        }

        throw new Error(`Unhandled request ${url}`)
      },
    )
  })

  afterEach(() => {
    vi.restoreAllMocks()
    vi.unstubAllGlobals()
  })

  it('renders encounter detail and sends the expected transition command', async () => {
    const user = userEvent.setup()

    renderWithApp(
      <Routes>
        <Route path="/encounters/:encounterId" element={<EncounterDetailPage />} />
      </Routes>,
      { route: '/encounters/enc-1' },
    )

    expect(await screen.findByText('Nguyen Thi A')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /Check in patient/i }))

    await waitFor(() => {
      expect(screen.getByText('APPLIED')).toBeInTheDocument()
    })
  })
})
