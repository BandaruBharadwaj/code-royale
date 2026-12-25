import { useCallback, useEffect, useMemo, useRef, useState } from 'react'

import * as auth from '../api/auth.js'
import { setAccess, setRenewSession } from '../api/client.js'
import { SessionContext } from './session.js'

const GUEST = { status: 'guest', user: null }

export default function SessionProvider({ children }) {
  const [session, setSession] = useState({ status: 'loading', user: null })
  // Counts sign-ins and sign-outs, so that a late answer cannot undo a newer one
  const changes = useRef(0)
  const renewing = useRef(null)

  const enter = useCallback(({ accessToken, user }) => {
    setAccess(accessToken, user.username)
    setSession({ status: 'member', user })
  }, [])

  const leave = useCallback((guest) => {
    setAccess(null, null)
    setSession(guest)
  }, [])

  const renew = useCallback(async () => {
    const before = changes.current
    try {
      const answer = await auth.refresh()
      if (changes.current !== before) return false
      enter(answer)
      return true
    } catch (error) {
      if (changes.current !== before) return false
      if (error.response?.status === 401) {
        leave(GUEST)
      } else {
        // The sign-in may still be valid, so a member stays on the page
        setSession((now) => (now.status === 'member' ? now : { status: 'unreachable', user: null }))
      }
      return false
    }
  }, [enter, leave])

  /** Several requests can notice an expired token at once. They share one renewal. */
  const renewOnce = useCallback(() => {
    renewing.current ??= renew().finally(() => {
      renewing.current = null
    })
    return renewing.current
  }, [renew])

  // Signs a returning player in with the cookie
  useEffect(() => {
    setRenewSession(renewOnce)
    renewOnce()
    return () => setRenewSession(null)
  }, [renewOnce])

  const value = useMemo(
    () => ({
      ...session,
      async register(account) {
        const answer = await auth.register(account)
        changes.current++
        enter(answer)
      },
      async login(credentials) {
        const answer = await auth.login(credentials)
        changes.current++
        enter(answer)
      },
      /** Fails if the server cannot be reached, because then the cookie is still valid. */
      async logout() {
        await auth.logout()
        changes.current++
        leave({ ...GUEST, loggedOut: true })
      },
      setUser(user) {
        setSession({ status: 'member', user })
      },
      retry() {
        setSession({ status: 'loading', user: null })
        return renewOnce()
      },
    }),
    [session, enter, leave, renewOnce],
  )

  return <SessionContext value={value}>{children}</SessionContext>
}
