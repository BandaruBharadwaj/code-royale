import { useState } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router'

import { describeError } from '../api/errors.js'
import { useProgress } from '../progress/progress.js'
import { useSession } from '../session/session.js'
import Avatar from './Avatar.jsx'
import Brand from './Brand.jsx'
import NewRank from './NewRank.jsx'
import NotificationBell from './NotificationBell.jsx'
import { formatNumber } from './progressLabels.js'
import Toasts from './Toasts.jsx'
import './MemberLayout.css'

/** The frame around all pages for players. */
export default function MemberLayout() {
  const { user, logout } = useSession()
  const { progress } = useProgress()
  const { pathname } = useLocation()
  const [error, setError] = useState(null)
  const level = progress && `Level ${progress.progress.level}, ${formatNumber(progress.progress.xp)} XP`

  async function signOut() {
    // Without a password, there is no way back into this account
    if (user.guest && !window.confirm('Log out? You cannot come back to this guest account afterwards.')) return
    setError(null)
    try {
      await logout()
    } catch (reason) {
      setError(`You are still signed in. ${describeError(reason).message}`)
    }
  }

  return (
    <>
      <header className="topbar">
        <div className="topbar__inner wrap">
          <Brand />
          <nav aria-label="Main">
            <NavLink to="/arena">Arena</NavLink>
            <NavLink to="/practice">Practice</NavLink>
            <NavLink to="/leaderboard">Leaderboard</NavLink>
            {user.roles.includes('ADMIN') && <NavLink to="/admin">Admin</NavLink>}
            <NavLink className="topbar__me" to={`/players/${user.username}`}>
              <Avatar avatarKey={user.avatarKey} size="small" />
              <span>{user.displayName}</span>
            </NavLink>
          </nav>
          <div className="topbar__tools">
            <NavLink
              className="topbar__xp"
              to="/achievements"
              aria-label={level ? `${level}, achievements` : undefined}
            >
              {level ?? 'Achievements'}
            </NavLink>
            {/* The key closes the list when the player goes to another page */}
            <NotificationBell key={pathname} />
            <button className="button button--quiet" type="button" onClick={signOut}>
              Log out
            </button>
          </div>
        </div>
      </header>
      {error && (
        <p className="form-error wrap topbar__error" role="alert">
          {error}
        </p>
      )}
      <Outlet />
      <Toasts />
      <NewRank />
    </>
  )
}
