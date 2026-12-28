import { Link } from 'react-router'

import { useSession } from '../session/session.js'
import './GuestHint.css'

/** Tells guests how to keep what they have earned. Everybody else does not see it. */
export default function GuestHint() {
  if (!useSession().user.guest) return null
  return (
    <aside className="guest-hint">
      <p>You play as a guest, so your progress exists only in this browser.</p>
      <Link className="button button--quiet" to="/account">
        Keep your progress
      </Link>
    </aside>
  )
}
