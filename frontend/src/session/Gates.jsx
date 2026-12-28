import { Navigate, Outlet, useLocation } from 'react-router'

import Brand from '../components/Brand.jsx'
import NotFoundPage from '../pages/NotFoundPage.jsx'
import ProgressProvider from '../progress/ProgressProvider.jsx'
import { useSession } from './session.js'
import './Gates.css'

/**
 * Pages for players, also for guests. Visitors sign in first and then arrive where they wanted to go. After
 * logging out they start fresh, because the next person may be someone else.
 */
export function MembersOnly() {
  const { status, user, loggedOut } = useSession()
  const location = useLocation()

  if (status === 'member') {
    return (
      // The key makes sure that nobody sees what another player has collected
      <ProgressProvider key={user.username}>
        <Outlet />
      </ProgressProvider>
    )
  }
  if (status === 'visitor') {
    const state = loggedOut ? null : { from: location.pathname + location.search }
    return <Navigate to="/login" replace state={state} />
  }
  return <Waiting />
}

/**
 * Pages for admins, inside MembersOnly. This only keeps the website tidy: the backend is what
 * refuses everybody else.
 */
export function AdminsOnly() {
  const { user } = useSession()

  return user.roles.includes('ADMIN') ? <Outlet /> : <NotFoundPage />
}

/** Sign-in pages. Someone who is signed in already goes straight on. */
export function VisitorsOnly() {
  const { status } = useSession()
  const location = useLocation()

  if (status === 'visitor') return <Outlet />
  if (status === 'member') return <Navigate to={location.state?.from ?? '/arena'} replace />
  return <Waiting />
}

function Waiting() {
  const { status, retry } = useSession()

  return (
    <main className="waiting wrap">
      <Brand />
      {status === 'loading' ? (
        <p role="status">Loading your profile…</p>
      ) : (
        <div role="alert">
          <h1>The server does not answer</h1>
          <p>Your account is safe. Check your connection, or try again in a moment.</p>
          <button className="button" type="button" onClick={retry}>
            Try again
          </button>
        </div>
      )}
    </main>
  )
}
