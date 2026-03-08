import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { renderWithApp } from '@/app/test-utils.tsx'
import PatientsPage from '@/pages/PatientsPage.tsx'

describe('PatientsPage', () => {
  beforeEach(() => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(
      async (input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input)

        if (url.includes('/patients/search')) {
          return new Response(
            JSON.stringify({
              items: [
                {
                  id: 'pat-1',
                  hospitalNumber: 'HN-100',
                  fullName: 'Nguyen Thi A',
                  dateOfBirth: '1990-05-01',
                  gender: 'FEMALE',
                  primaryIdentifier: 'CCCD-1',
                },
              ],
            }),
          )
        }

        if (url.endsWith('/patients/register') && init?.method === 'POST') {
          return new Response(
            JSON.stringify({
              id: 'pat-2',
              hospitalNumber: 'HN-200',
              fullName: 'Le Van B',
              dateOfBirth: '1988-04-01',
              gender: 'MALE',
              primaryIdentifier: 'CCCD-2',
            }),
          )
        }

        if (url.endsWith('/encounters') && init?.method === 'POST') {
          return new Response(
            JSON.stringify({
              encounterId: 'enc-1',
              outcome: 'APPLIED',
              auditReference: 'aud-1',
            }),
          )
        }

        throw new Error(`Unhandled request ${url}`)
      },
    )
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('renders search results from the patient index', async () => {
    renderWithApp(<PatientsPage />)

    expect(await screen.findByText('Nguyen Thi A')).toBeInTheDocument()
    expect(screen.getByText('HN-100 · CCCD-1')).toBeInTheDocument()
  })

  it('submits the register patient form', async () => {
    const user = userEvent.setup()

    renderWithApp(<PatientsPage />)

    await user.type(screen.getByLabelText(/^Hospital number$/i), 'HN-200')
    await user.type(screen.getByLabelText(/^Full name$/i), 'Le Van B')
    await user.type(screen.getByLabelText(/^Primary identifier$/i), 'CCCD-2')
    await user.type(screen.getByLabelText(/^Date of birth$/i), '1988-04-01')
    await user.click(screen.getByRole('button', { name: /Register patient/i }))

    await waitFor(() => {
      expect(screen.getByText('Registered')).toBeInTheDocument()
    })
  })
})
