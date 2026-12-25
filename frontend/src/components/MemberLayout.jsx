import { useState } from 'react'
import { NavLink, Outlet } from 'react-router'

import { describeError } from '../api/errors.js'
import { useSession } from '../session/session.js'
import Avatar from './Avatar.jsx'
import Brand from './Brand.jsx'
import './MemberLayout.css'

/** The frame around all pages for players. */
export default function MemberLayout() {
  const { user, logout } = useSession()
  const [error, setError] = useState(null)

  async function signOut() {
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
            {user.roles.includes('ADMIN') && <NavLink to="/admin">Admin</NavLink>}
            <NavLink className="topbar__me" to={`/players/${user.username}`}>
              <Avatar avatarKey={user.avatarKey} size="small" />
              <span>{user.displayName}</span>
            </NavLink>
          </nav>
          <button className="button button--quiet" type="button" onClick={signOut}>
            Log out
          </button>
        </div>
      </header>
      {error && (
        <p className="form-error wrap topbar__error" role="alert">
          {error}
        </p>
      )}
      <Outlet />
    </>
  )
}
