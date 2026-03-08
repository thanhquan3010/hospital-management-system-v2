import { Suspense, lazy } from 'react'
import { Navigate, RouterProvider, createBrowserRouter } from 'react-router-dom'

const DashboardPage = lazy(() => import('@/pages/DashboardPage.tsx'))
const PatientsPage = lazy(() => import('@/pages/PatientsPage.tsx'))
const EncountersPage = lazy(() => import('@/pages/EncountersPage.tsx'))
const EncounterDetailPage = lazy(() => import('@/pages/EncounterDetailPage.tsx'))
const NotFoundPage = lazy(() => import('@/pages/NotFoundPage.tsx'))

const router = createBrowserRouter([
  {
    path: '/',
    element: <Navigate replace to="/dashboard" />,
  },
  {
    path: '/dashboard',
    element: <DashboardPage />,
  },
  {
    path: '/patients',
    element: <PatientsPage />,
  },
  {
    path: '/encounters',
    element: <EncountersPage />,
  },
  {
    path: '/encounters/:encounterId',
    element: <EncounterDetailPage />,
  },
  {
    path: '*',
    element: <NotFoundPage />,
  },
])

export function AppRouter() {
  return (
    <Suspense fallback={<div className="route-shell">Loading workspace...</div>}>
      <RouterProvider router={router} />
    </Suspense>
  )
}
