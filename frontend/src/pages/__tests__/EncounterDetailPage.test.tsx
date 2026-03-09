import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router-dom'
import { renderWithApp } from '@/app/test-utils.tsx'
import EncounterDetailPage from '@/pages/EncounterDetailPage.tsx'

const timeline = [
  {
    id: 'evt-1',
    label: 'Encounter opened',
    description: 'Reception created the intake record.',
    eventType: 'EncounterOpened',
    at: '2026-03-08T23:10:00Z',
    actorRole: 'RECEPTIONIST',
  },
]

function buildEncounterResponse(overrides: Record<string, unknown> = {}) {
  return {
    id: 'enc-1',
    patientId: 'pat-1',
    patientName: 'Nguyen Thi A',
    patientHospitalNumber: 'HN-100',
    state: 'REGISTERED',
    archetype: 'EMERGENCY_VISIT',
    departmentId: 'dep-er',
    responsibleRole: 'RECEPTIONIST',
    responsibleUserId: 'usr-rec-1',
    operationalMode: 'NORMAL',
    updatedAt: '2026-03-08T23:12:00Z',
    version: 1,
    openedAt: '2026-03-08T23:10:00Z',
    reason: 'ER intake',
    handoff: null,
    discharge: null,
    tasks: [],
    timeline,
    ...overrides,
  }
}

describe('EncounterDetailPage', () => {
  let currentEncounterResponse = buildEncounterResponse()

  class MockEventSource {
    static latestInstance: MockEventSource | null = null

    onopen: (() => void) | null = null
    onmessage: ((event: MessageEvent<string>) => void) | null = null
    onerror: (() => void) | null = null

    constructor() {
      MockEventSource.latestInstance = this
    }

    close() {}

    emitMessage(data = '{}') {
      this.onmessage?.(new MessageEvent('message', { data }))
    }
  }

  beforeEach(() => {
    currentEncounterResponse = buildEncounterResponse()
    MockEventSource.latestInstance = null

    vi.stubGlobal('EventSource', MockEventSource)

    vi.spyOn(globalThis, 'fetch').mockImplementation(
      async (input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input)

        if (url.includes('/encounters/enc-1') && (init?.method ?? 'GET') === 'GET') {
          return new Response(JSON.stringify(currentEncounterResponse))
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

  it('hydrates handoff draft state from the encounter detail projection', async () => {
    currentEncounterResponse = buildEncounterResponse({
      state: 'HANDOFF_PENDING',
      version: 7,
      handoff: {
        handoffId: 'han-1',
        targetRole: 'NURSE',
        targetUserId: 'usr-nurse-2',
        targetDepartmentId: null,
        urgency: 'HIGH',
        clinicalSummary: 'Patient stabilized and ready for ward follow-up.',
        openOrderIds: ['ord-1', 'ord-2'],
        pendingTaskIds: ['tsk-1'],
        blockers: ['Awaiting bed assignment'],
        status: 'PENDING',
        requestedAt: '2026-03-09T01:00:00Z',
        timeoutAt: '2026-03-09T01:05:00Z',
        acceptedAt: null,
        acceptedBy: null,
        acceptComment: null,
      },
      tasks: [
        {
          id: 'task-1',
          type: 'HANDOFF_ACCEPTANCE',
          status: 'OPEN',
          priority: 'HIGH',
          assigneeRole: 'NURSE',
          assigneeUserId: 'usr-nurse-2',
          title: 'Accept clinical handoff',
          description: 'Review the incoming handoff.',
          createdAt: '2026-03-09T01:00:00Z',
        },
      ],
    })

    renderWithApp(
      <Routes>
        <Route path="/encounters/:encounterId" element={<EncounterDetailPage />} />
      </Routes>,
      { route: '/encounters/enc-1' },
    )

    expect(await screen.findByLabelText(/Clinical summary draft/i)).toHaveValue(
      'Patient stabilized and ready for ward follow-up.',
    )
    expect(screen.getByLabelText(/Target role draft/i)).toHaveValue('NURSE')
    expect(screen.getByLabelText(/Target user draft/i)).toHaveValue('usr-nurse-2')
    expect(screen.getByLabelText(/Urgency draft/i)).toHaveValue('HIGH')
    expect(screen.getByLabelText(/Open order ids draft/i)).toHaveValue('ord-1\nord-2')
    expect(screen.getByLabelText(/Pending task ids draft/i)).toHaveValue('tsk-1')
    expect(screen.getByLabelText(/Blockers draft/i)).toHaveValue('Awaiting bed assignment')
    expect(screen.getByText('Accept clinical handoff')).toBeInTheDocument()
  })

  it('resets unsaved handoff draft edits when fresher encounter detail arrives', async () => {
    currentEncounterResponse = buildEncounterResponse({
      state: 'HANDOFF_PENDING',
      version: 7,
      handoff: {
        handoffId: 'han-1',
        targetRole: 'NURSE',
        targetUserId: '',
        targetDepartmentId: 'dep-ward',
        urgency: 'HIGH',
        clinicalSummary: 'Initial projection summary.',
        openOrderIds: ['ord-1'],
        pendingTaskIds: ['tsk-1'],
        blockers: ['Awaiting bed assignment'],
        status: 'PENDING',
        requestedAt: '2026-03-09T01:00:00Z',
        timeoutAt: '2026-03-09T01:05:00Z',
        acceptedAt: null,
        acceptedBy: null,
        acceptComment: null,
      },
    })

    const user = userEvent.setup()

    renderWithApp(
      <Routes>
        <Route path="/encounters/:encounterId" element={<EncounterDetailPage />} />
      </Routes>,
      { route: '/encounters/enc-1' },
    )

    const clinicalSummaryInput = await screen.findByLabelText(/Clinical summary draft/i)
    const blockersInput = screen.getByLabelText(/Blockers draft/i)

    await user.clear(clinicalSummaryInput)
    await user.type(clinicalSummaryInput, 'Unsaved manual edit')
    await user.clear(blockersInput)
    await user.type(blockersInput, 'Unsaved blocker change')

    currentEncounterResponse = buildEncounterResponse({
      state: 'HANDOFF_PENDING',
      version: 8,
      handoff: {
        handoffId: 'han-1',
        targetRole: 'NURSE',
        targetUserId: 'usr-nurse-2',
        targetDepartmentId: null,
        urgency: 'CRITICAL',
        clinicalSummary: 'Refetched projection summary.',
        openOrderIds: ['ord-9'],
        pendingTaskIds: ['tsk-9'],
        blockers: ['Bed assigned'],
        status: 'ACCEPTED',
        requestedAt: '2026-03-09T01:00:00Z',
        timeoutAt: '2026-03-09T01:05:00Z',
        acceptedAt: '2026-03-09T01:04:00Z',
        acceptedBy: 'usr-nurse-2',
        acceptComment: 'Accepted for ward follow-up',
      },
    })

    MockEventSource.latestInstance?.emitMessage()

    await waitFor(() => {
      expect(screen.getByLabelText(/Clinical summary draft/i)).toHaveValue(
        'Refetched projection summary.',
      )
    })

    expect(screen.getByLabelText(/Target user draft/i)).toHaveValue('usr-nurse-2')
    expect(screen.getByLabelText(/Urgency draft/i)).toHaveValue('CRITICAL')
    expect(screen.getByLabelText(/Blockers draft/i)).toHaveValue('Bed assigned')
    expect(screen.getByLabelText(/Accept comment draft/i)).toHaveValue(
      'Accepted for ward follow-up',
    )
  })
})
